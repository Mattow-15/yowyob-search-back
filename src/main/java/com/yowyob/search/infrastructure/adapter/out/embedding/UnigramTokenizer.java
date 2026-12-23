package com.yowyob.search.infrastructure.adapter.out.embedding;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Découpe un texte en morceaux connus du modèle (SentencePiece « Unigram », vocabulaire XLM-RoBERTa),
 * avec le même résultat que la bibliothèque Hugging Face mais dix fois moins de mémoire.
 *
 * <p>Étapes : normalisation des caractères, séparation aux espaces, puis pour chaque mot le découpage
 * le plus probable (Viterbi). Immuable, donc utilisable par plusieurs threads à la fois.
 */
class UnigramTokenizer {

    private static final long BEGIN = 0;
    private static final long END = 2;
    /** Remplace l'espace devant chaque mot. */
    private static final char WORD_START = '\u2581';
    private static final double UNKNOWN_PENALTY = 10;
    private static final Pattern SPACES = Pattern.compile("\\p{IsWhite_Space}+");
    /** Jetons réservés, reconnus tels quels dans le texte ; {@code <mask>} absorbe les espaces qui précèdent. */
    private static final Pattern RESERVED =
            Pattern.compile("<s>|<pad>|</s>|<unk>|\\p{IsWhite_Space}*<mask>");

    private final Map<String, Integer> ids;
    private final double[] scores;
    private final int unknownId;
    private final double unknownScore;
    private final int longestPiece;
    private final CharacterNormalizer normalizer;

    private UnigramTokenizer(Map<String, Integer> ids, double[] scores, int unknownId,
            CharacterNormalizer normalizer) {
        this.ids = ids;
        this.scores = scores;
        this.unknownId = unknownId;
        this.normalizer = normalizer;
        double lowest = Double.POSITIVE_INFINITY;
        for (double score : scores) {
            lowest = Math.min(lowest, score);
        }
        this.unknownScore = lowest - UNKNOWN_PENALTY;
        this.longestPiece = ids.keySet().stream().mapToInt(String::length).max().orElse(1);
    }

    /** Lit un fichier {@code tokenizer.json} au fil de l'eau, sans le charger entièrement en mémoire. */
    static UnigramTokenizer load(InputStream json) throws IOException {
        Map<String, Integer> ids = new HashMap<>(400_000);
        double[] scores = new double[300_000];
        int count = 0;
        int unknownId = -1;
        CharacterNormalizer normalizer = null;
        try (JsonParser parser = new ObjectMapper().createParser(json)) {
            while (parser.nextToken() != null) {
                if (parser.currentToken() != JsonToken.FIELD_NAME) {
                    continue;
                }
                switch (parser.currentName()) {
                    case "precompiled_charsmap" -> {
                        parser.nextToken();
                        normalizer = new CharacterNormalizer(parser.getBinaryValue());
                    }
                    case "unk_id" -> unknownId = parser.nextIntValue(-1);
                    case "vocab" -> {
                        parser.nextToken();
                        while (parser.nextToken() == JsonToken.START_ARRAY) {
                            ids.put(parser.nextTextValue(), count);
                            parser.nextToken();
                            if (count == scores.length) {
                                scores = Arrays.copyOf(scores, count * 2);
                            }
                            scores[count++] = parser.getDoubleValue();
                            parser.nextToken();
                        }
                    }
                    default -> { }
                }
            }
        }
        if (count == 0 || unknownId < 0 || normalizer == null) {
            throw new IOException("Fichier de découpage incomplet ou d'un autre type que Unigram");
        }
        return new UnigramTokenizer(ids, Arrays.copyOf(scores, count), unknownId, normalizer);
    }

    /** Identifiants des morceaux, encadrés par les marqueurs de début et de fin, {@code maxTokens} au plus. */
    long[] encode(String text, int maxTokens) {
        List<Integer> pieces = new ArrayList<>();
        Matcher reserved = RESERVED.matcher(text);
        int from = 0;
        while (reserved.find()) {
            encodeText(text.substring(from, reserved.start()), pieces, maxTokens);
            pieces.add(ids.get(reserved.group().strip()));
            from = reserved.end();
        }
        encodeText(text.substring(from), pieces, maxTokens);

        int kept = Math.min(pieces.size(), maxTokens - 2);
        long[] tokens = new long[kept + 2];
        tokens[0] = BEGIN;
        for (int i = 0; i < kept; i++) {
            tokens[i + 1] = pieces.get(i);
        }
        tokens[kept + 1] = END;
        return tokens;
    }

    private void encodeText(String text, List<Integer> pieces, int enough) {
        for (String word : SPACES.split(normalizer.normalize(text))) {
            if (pieces.size() >= enough) {
                return;
            }
            if (word.isEmpty()) {
                continue;
            }
            String marked = word.charAt(0) == WORD_START ? word : WORD_START + word;
            int start = 0;
            for (int next = marked.indexOf(WORD_START, 1); next >= 0; next = marked.indexOf(WORD_START, next + 1)) {
                encodeWord(marked.substring(start, next), pieces);
                start = next;
            }
            encodeWord(marked.substring(start), pieces);
        }
    }

    /** Découpage dont la somme des scores est la plus haute. */
    private void encodeWord(String word, List<Integer> pieces) {
        int length = word.length();
        double[] best = new double[length + 1];
        int[] startOf = new int[length + 1];
        int[] idOf = new int[length + 1];
        Arrays.fill(startOf, -1);
        for (int start = 0; start < length;) {
            int characterEnd = start + Character.charCount(word.codePointAt(start));
            boolean characterKnown = false;
            int lastEnd = Math.min(length, start + longestPiece);
            for (int end = characterEnd; end <= lastEnd;
                    end += end < length ? Character.charCount(word.codePointAt(end)) : 1) {
                Integer id = ids.get(word.substring(start, end));
                if (id != null) {
                    characterKnown |= end == characterEnd;
                    keepIfBetter(best, startOf, idOf, start, end, id, scores[id]);
                }
            }
            if (!characterKnown) {
                keepIfBetter(best, startOf, idOf, start, characterEnd, unknownId, unknownScore);
            }
            start = characterEnd;
        }
        int insertAt = pieces.size();
        int previous = -1;
        for (int end = length; end > 0; end = startOf[end]) {
            // Des caractères inconnus qui se suivent ne comptent que pour un morceau.
            if (idOf[end] != unknownId || previous != unknownId) {
                pieces.add(insertAt, idOf[end]);
            }
            previous = idOf[end];
        }
    }

    private static void keepIfBetter(double[] best, int[] startOf, int[] idOf, int start, int end, int id,
            double score) {
        double candidate = best[start] + score;
        if (startOf[end] < 0 || candidate > best[end]) {
            best[end] = candidate;
            startOf[end] = start;
            idOf[end] = id;
        }
    }
}
