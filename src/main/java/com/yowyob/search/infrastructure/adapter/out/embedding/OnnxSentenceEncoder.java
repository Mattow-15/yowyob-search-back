package com.yowyob.search.infrastructure.adapter.out.embedding;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Modèle {@code paraphrase-multilingual-MiniLM-L12-v2} compact (ONNX, 8 bits) : texte → 384 nombres.
 * Même calcul que sentence-transformers : 128 tokens au plus, puis moyenne des tokens.
 * Utilisable par plusieurs threads à la fois.
 */
class OnnxSentenceEncoder implements AutoCloseable {

    static final int DIMENSIONS = 384;
    private static final int MAX_TOKENS = 128;

    static {
        // DJL envoie sinon des statistiques à son éditeur et interroge le réseau au premier usage.
        System.setProperty("OPT_OUT_TRACKING", "true");
        System.setProperty("ai.djl.offline", "true");
    }

    private final OrtEnvironment environment = OrtEnvironment.getEnvironment();
    private final HuggingFaceTokenizer tokenizer;
    private final OrtSession session;

    /** Charge le modèle depuis le classpath. */
    OnnxSentenceEncoder(int threads) throws IOException, OrtException {
        try (InputStream vocabulary = open("/embedding/tokenizer.json")) {
            tokenizer = HuggingFaceTokenizer.newInstance(vocabulary, Map.of(
                    "truncation", "true", "maxLength", String.valueOf(MAX_TOKENS), "padding", "false"));
        }
        // Lu depuis un fichier : le charger par la mémoire Java doublerait sa taille au démarrage.
        Path model = Files.createTempFile("embedding-", ".onnx");
        try (InputStream content = open("/embedding/model.onnx");
                OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            Files.copy(content, model, StandardCopyOption.REPLACE_EXISTING);
            options.setIntraOpNumThreads(Math.max(threads, 1));
            options.setInterOpNumThreads(1);
            // Rend la mémoire après chaque calcul au lieu de la garder en réserve.
            options.setCPUArenaAllocator(false);
            options.setMemoryPatternOptimization(false);
            session = environment.createSession(model.toString(), options);
        } finally {
            Files.deleteIfExists(model);
        }
    }

    float[] encode(String text) throws OrtException {
        Encoding encoding = tokenizer.encode(text);
        long[] mask = encoding.getAttentionMask();
        Map<String, OnnxTensor> inputs = new HashMap<>();
        try {
            for (String name : session.getInputNames()) {
                inputs.put(name, OnnxTensor.createTensor(environment, new long[][] {switch (name) {
                    case "input_ids" -> encoding.getIds();
                    case "attention_mask" -> mask;
                    case "token_type_ids" -> new long[mask.length];
                    default -> throw new IllegalStateException("Entrée inconnue du modèle : " + name);
                }}));
            }
            try (OrtSession.Result result = session.run(inputs)) {
                return average(((float[][][]) result.get(0).getValue())[0], mask);
            }
        } finally {
            inputs.values().forEach(OnnxTensor::close);
        }
    }

    private static float[] average(float[][] tokens, long[] mask) {
        float[] mean = new float[DIMENSIONS];
        int count = 0;
        for (int t = 0; t < tokens.length; t++) {
            if (mask[t] == 1) {
                count++;
                for (int d = 0; d < DIMENSIONS; d++) {
                    mean[d] += tokens[t][d];
                }
            }
        }
        for (int d = 0; d < DIMENSIONS; d++) {
            mean[d] /= Math.max(count, 1);
        }
        return mean;
    }

    private static InputStream open(String resource) throws IOException {
        InputStream stream = OnnxSentenceEncoder.class.getResourceAsStream(resource);
        if (stream == null) {
            throw new IOException("Ressource absente du programme : " + resource);
        }
        return stream;
    }

    @Override
    public void close() {
        tokenizer.close();
        try {
            session.close();
        } catch (OrtException exception) {
            throw new UncheckedIOException(new IOException(exception));
        }
    }
}
