package com.minos.bootstrap.watch;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Synthetic projects, identical from one run to the next: many small typed files that import one another. */
final class GeneratedProject {

    static final String IGNORED_DIRECTORY = "build";
    private static final int FILES_PER_DIRECTORY = 25;
    private static final int METHODS = 8;

    private GeneratedProject() {
    }

    enum Language {
        TYPESCRIPT(".ts"),
        JAVA(".java");

        private final String extension;

        Language(String extension) {
            this.extension = extension;
        }

        static Language of(String name) {
            return valueOf(name.toUpperCase(Locale.ROOT));
        }
    }

    /** A project of {@code files} sources; a Java project takes the build file of {@code model}. */
    static Path create(Path root, Language language, int files, Path model) throws IOException {
        Files.createDirectories(root);
        ignoreBuildOutput(root);
        if (language == Language.JAVA) {
            Files.copy(model.resolve("pom.xml"), root.resolve("pom.xml"));
        } else {
            Files.writeString(root.resolve("package.json"),
                    "{\n  \"name\": \"watch-bench\",\n  \"version\": \"1.0.0\",\n  \"private\": true\n}\n");
            Files.writeString(root.resolve("tsconfig.json"), """
                    {
                      "compilerOptions": {
                        "target": "ES2022",
                        "module": "CommonJS",
                        "moduleResolution": "Node",
                        "rootDir": ".",
                        "outDir": "dist",
                        "strict": true,
                        "skipLibCheck": true
                      },
                      "include": ["src/**/*.ts"]
                    }
                    """);
        }
        for (int index = 0; index < files; index++) {
            Path file = root.resolve(language == Language.JAVA ? "src/main/java" : "src")
                    .resolve(directory(index)).resolve(name(index) + language.extension);
            Files.createDirectories(file.getParent());
            Files.writeString(file, language == Language.JAVA ? java(index) : typescript(index));
        }
        return root;
    }

    /** Adds the ignored directory of the bench to the ignore rules of a project, which it keeps. */
    static void ignoreBuildOutput(Path root) throws IOException {
        Files.writeString(root.resolve(".gitignore"), "\n" + IGNORED_DIRECTORY + "/\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /** A copy of an existing project, without what its own builds left. */
    static Path copy(Path source, Path root) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
                if (List.of("target", "dist", "node_modules", ".minos-m0").contains(directory.getFileName().toString())) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectories(root.resolve(source.relativize(directory).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.copy(file, root.resolve(source.relativize(file).toString()));
                return FileVisitResult.CONTINUE;
            }
        });
        return root;
    }

    /** The visible sources of the language, in path order. */
    static List<Path> sources(Path root, Language language) throws IOException {
        List<Path> sources = new ArrayList<>();
        for (String path : VisibleTree.scan(root).keySet()) {
            if (path.endsWith(language.extension)) sources.add(root.resolve(path));
        }
        return sources;
    }

    private static String directory(int index) {
        return "module" + index / FILES_PER_DIRECTORY;
    }

    private static String name(int index) {
        return "Component" + index;
    }

    /** The earlier files one file uses: no cycle, and links inside a directory as well as between directories. */
    private static List<Integer> dependencies(int index) {
        return List.of(index - 1, index - 7, index - 40).stream().filter(value -> value >= 0).toList();
    }

    private static String typescript(int index) {
        String name = name(index);
        StringBuilder source = new StringBuilder();
        for (int used : dependencies(index)) {
            source.append("import { ").append(name(used)).append(" } from \"../").append(directory(used)).append('/')
                    .append(name(used)).append("\";\n");
        }
        source.append("\nexport interface ").append(name).append("Options {\n  readonly label: string;\n")
                .append("  readonly weight: number;\n}\n\nexport class ").append(name).append(" {\n")
                .append("  private total = 0;\n\n  constructor(private readonly options: ").append(name)
                .append("Options) {}\n");
        for (int method = 0; method < METHODS; method++) {
            source.append("\n  step").append(method).append("(value: number): number {\n    this.total += value * ")
                    .append(method + 1).append(" + this.options.weight;\n    return this.total;\n  }\n");
        }
        for (int used : dependencies(index)) {
            source.append("\n  with").append(name(used)).append("(other: ").append(name(used))
                    .append("): number {\n    return this.step0(other.step1(").append(used).append("));\n  }\n");
        }
        return source.append("}\n").toString();
    }

    private static String java(int index) {
        String name = name(index);
        StringBuilder source = new StringBuilder("package ").append(directory(index)).append(";\n\n");
        for (int used : dependencies(index)) {
            if (!directory(used).equals(directory(index))) {
                source.append("import ").append(directory(used)).append('.').append(name(used)).append(";\n");
            }
        }
        source.append("\npublic final class ").append(name).append(" {\n    private int total;\n");
        for (int method = 0; method < METHODS; method++) {
            source.append("\n    public int step").append(method).append("(int value) {\n        total += value * ")
                    .append(method + 1).append(";\n        return total;\n    }\n");
        }
        for (int used : dependencies(index)) {
            source.append("\n    public int with").append(name(used)).append('(').append(name(used))
                    .append(" other) {\n        return step0(other.step1(").append(used).append("));\n    }\n");
        }
        return source.append("}\n").toString();
    }
}
