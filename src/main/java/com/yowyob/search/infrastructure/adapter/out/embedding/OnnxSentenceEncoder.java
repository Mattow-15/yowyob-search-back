package com.yowyob.search.infrastructure.adapter.out.embedding;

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
import java.util.Arrays;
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

    private final OrtEnvironment environment = OrtEnvironment.getEnvironment();
    private final UnigramTokenizer tokenizer;
    private final OrtSession session;

    /** Charge le modèle depuis le classpath. */
    OnnxSentenceEncoder(int threads) throws IOException, OrtException {
        try (InputStream vocabulary = open("/embedding/tokenizer.json")) {
            tokenizer = UnigramTokenizer.load(vocabulary);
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
        long[] tokens = tokenizer.encode(text, MAX_TOKENS);
        long[] mask = new long[tokens.length];
        Arrays.fill(mask, 1);
        Map<String, OnnxTensor> inputs = new HashMap<>();
        try {
            for (String name : session.getInputNames()) {
                inputs.put(name, OnnxTensor.createTensor(environment, new long[][] {switch (name) {
                    case "input_ids" -> tokens;
                    case "attention_mask" -> mask;
                    case "token_type_ids" -> new long[mask.length];
                    default -> throw new IllegalStateException("Entrée inconnue du modèle : " + name);
                }}));
            }
            try (OrtSession.Result result = session.run(inputs)) {
                return average(((float[][][]) result.get(0).getValue())[0]);
            }
        } finally {
            inputs.values().forEach(OnnxTensor::close);
        }
    }

    private static float[] average(float[][] tokens) {
        float[] mean = new float[DIMENSIONS];
        for (float[] token : tokens) {
            for (int d = 0; d < DIMENSIONS; d++) {
                mean[d] += token[d] / tokens.length;
            }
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
        try {
            session.close();
        } catch (OrtException exception) {
            throw new UncheckedIOException(new IOException(exception));
        }
    }
}
