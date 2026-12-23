package com.yowyob.search.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Garde-fou : les dépendances vont toujours de l'extérieur (technique) vers l'intérieur (métier). */
class HexagonalArchitectureTest {

    private static final Path ROOT = Path.of("src/main/java/com/yowyob/search");

    @Test
    void domainDependsOnNothingButJava() throws IOException {
        assertThat(violations("domain", "(?!java\\.|com\\.yowyob\\.search\\.domain\\.)\\S+")).isEmpty();
    }

    @Test
    void applicationKnowsNeitherSpringNorAdapters() throws IOException {
        assertThat(violations("application", "(?!java\\.|reactor\\.core\\.publisher\\.|org\\.slf4j\\."
                + "|com\\.yowyob\\.search\\.(domain|application)\\.)\\S+")).isEmpty();
    }

    @Test
    void inboundAdaptersDoNotUseServicesOrOutboundAdaptersDirectly() throws IOException {
        assertThat(violations("infrastructure/adapter/in",
                "com\\.yowyob\\.search\\.(application\\.(service|port\\.out)|infrastructure\\.adapter\\.out)\\.\\S+"))
                .isEmpty();
    }

    @Test
    void outboundAdaptersDoNotUseServicesOrInboundAdapters() throws IOException {
        assertThat(violations("infrastructure/adapter/out",
                "com\\.yowyob\\.search\\.(application\\.(service|port\\.in)|infrastructure\\.adapter\\.in)\\.\\S+"))
                .isEmpty();
    }

    private static List<String> violations(String folder, String forbiddenImport) throws IOException {
        Pattern pattern = Pattern.compile("^import (static )?" + forbiddenImport + ";");
        try (Stream<Path> files = Files.walk(ROOT.resolve(folder))) {
            List<Path> sources = files.filter(file -> file.toString().endsWith(".java")).toList();
            assertThat(sources).isNotEmpty();
            return sources.stream().flatMap(file -> lines(file)
                    .filter(line -> pattern.matcher(line).find())
                    .map(line -> file.getFileName() + " : " + line)).toList();
        }
    }

    private static Stream<String> lines(Path file) {
        try {
            return Files.readAllLines(file).stream();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
