package com.yowyob.search.infrastructure.adapter.out.embedding;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remplace les variantes de caractères par leur forme courante (« ﬁ » → « fi », « Ａ » → « A »…) selon
 * la table livrée avec le modèle : un arbre de préfixes compact (« double-array »), puis les textes de
 * remplacement terminés par un octet nul.
 */
class CharacterNormalizer {

    /**
     * Un caractère visible et ses accents. {@code \X} seul oublie deux cas : les accents qui suivent un
     * code non attribué, et ceux qui suivent les voyelles AM thaï et lao.
     */
    private static final Pattern VISIBLE_CHARACTER = Pattern.compile(
            "(?:\\p{Cn}[\\p{M}\\u200D]+|\\X)(?:[\\u0E33\\u0EB3][\\p{M}\\u200D]*)*");
    /** Au-delà, un caractère composé est traité élément par élément. */
    private static final int MAX_WHOLE_BYTES = 5;

    private final int[] tree;
    private final byte[] replacements;

    CharacterNormalizer(byte[] table) {
        ByteBuffer buffer = ByteBuffer.wrap(table).order(ByteOrder.LITTLE_ENDIAN);
        tree = new int[buffer.getInt() / Integer.BYTES];
        for (int i = 0; i < tree.length; i++) {
            tree[i] = buffer.getInt();
        }
        replacements = new byte[buffer.remaining()];
        buffer.get(replacements);
    }

    String normalize(String text) {
        StringBuilder result = new StringBuilder(text.length());
        Matcher characters = VISIBLE_CHARACTER.matcher(text);
        while (characters.find()) {
            String character = characters.group();
            byte[] bytes = character.getBytes(StandardCharsets.UTF_8);
            String whole = bytes.length <= MAX_WHOLE_BYTES ? replacement(bytes) : null;
            if (whole != null) {
                result.append(whole);
                continue;
            }
            character.codePoints().forEach(codePoint -> {
                String element = Character.toString(codePoint);
                String replaced = replacement(element.getBytes(StandardCharsets.UTF_8));
                result.append(replaced != null ? replaced : element);
            });
        }
        return result.toString();
    }

    /** Remplacement du plus court préfixe connu, ou null. */
    private String replacement(byte[] key) {
        int position = offset(tree[0]);
        for (byte element : key) {
            int label = element & 0xFF;
            if (label == 0) {
                return null;
            }
            position ^= label;
            int unit = tree[position];
            if ((unit & 0x800000FF) != label) {
                return null;
            }
            position ^= offset(unit);
            if ((unit >>> 8 & 1) == 1) {
                int start = tree[position] & 0x7FFFFFFF;
                int end = start;
                while (end < replacements.length && replacements[end] != 0) {
                    end++;
                }
                return new String(replacements, start, end - start, StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static int offset(int unit) {
        return unit >>> 10 << ((unit & 1 << 9) >>> 6);
    }
}
