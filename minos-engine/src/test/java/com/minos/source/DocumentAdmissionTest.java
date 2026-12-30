package com.minos.source;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which files a search in the documents may open: a closed list of formats, and names refused whatever their format. */
class DocumentAdmissionTest {

    @ParameterizedTest
    @ValueSource(strings = {"guide.md", "docs/guide.markdown", "LISEZMOI.MD", "docs/v1.2/notes.Md"})
    void aMarkdownFileBelongsToTheDocumentationOnly(String path) {
        assertTrue(DocumentAdmission.inScope(DocumentScope.DOCUMENTATION, path));
        assertFalse(DocumentAdmission.inScope(DocumentScope.CONFIGURATION, path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"app.yaml", "app.yml", "a/b/package.json", "Cargo.toml", "pom.xml", "log.properties",
            "APP.YAML", "App.Json"})
    void aConfigurationFileBelongsToTheConfigurationOnly(String path) {
        assertTrue(DocumentAdmission.inScope(DocumentScope.CONFIGURATION, path));
        assertFalse(DocumentAdmission.inScope(DocumentScope.DOCUMENTATION, path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"notes.txt", "Dockerfile", "docs.md/Dockerfile", "guide.mdx", "guide.md.bak", "guide.md~",
            "guide.", "md", "yaml/run", "app.yaml.template", "Main.java", "page.html", "guide.md:stream", ""})
    void anyOtherFileBelongsToNoScope(String path) {
        for (DocumentScope scope : DocumentScope.values()) {
            assertFalse(DocumentAdmission.inScope(scope, path), scope + " " + path);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {".env", ".env.yaml", ".environment.json", "my-secret.yml", "secrets.json", "password.toml",
            "passwd.xml", "client-credentials.json", "token.json", "apikey.yml", "api-key.yml", "api_key.properties",
            "private-key.json", "private_key.json", ".npmrc", ".pypirc", "settings.xml", "settings-security.xml",
            ".yarnrc.yml", "auth.json", "gradle.properties", "prod.tfvars.json", "service-account.json",
            "service_account_prod.yaml", "kubeconfig.yaml", "kubeconfig-prod.yml", "mot-de-passe.yml",
            "mots_de_passe.json",
            "motdepasse.properties", "identifiants.yml", "identifiants-prod.json", "jeton.toml", "jetons.json"})
    void aSecretNameIsRefusedAsAFileAsADirectoryAndInAnyCase(String name) {
        assertTrue(DocumentAdmission.secretNamed(name), name);
        assertTrue(DocumentAdmission.secretNamed("config/" + name), "nested file " + name);
        assertTrue(DocumentAdmission.secretNamed(name + "/base.yml"), "root directory " + name);
        assertTrue(DocumentAdmission.secretNamed("config/" + name + "/deep/base.yml"), "directory " + name);
        assertTrue(DocumentAdmission.secretNamed("config\\" + name + "\\base.yml"), "Windows separator " + name);
        assertTrue(DocumentAdmission.secretNamed("config/" + name.toUpperCase(Locale.ROOT)), "upper case " + name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"docs/keyboard.md", "environment.yml", "config/application.yml", "keys.json", "env.yaml",
            "docs/api/key.md", "app-settings.xml", "settings.xml.md", "npmrc.json", "private/key.yml", "pass.md"})
    void anOrdinaryNameCloseToASecretNameIsAdmitted(String path) {
        assertFalse(DocumentAdmission.secretNamed(path), path);
    }

    @ParameterizedTest
    @ValueSource(strings = {".docker/config.json", "deploy/.Docker/Config.json", ".claude/settings.local.json",
            "docs/mot-de-passe.md", "docs/mots-de-passe-des-clients.md", "config/base-mot-de-passe.yml",
            "config/les-jetons.json", "docs/identifiants.md", "docs/Jeton.md", "jetons/prod.md",
            "config/my-service-account.json", "prod-kubeconfig.yaml", "prod-kubeconfig/base.yml"})
    void aSecretNameOfAPageOrOfAToolIsRefused(String path) {
        assertTrue(DocumentAdmission.secretNamed(path), path);
    }

    @ParameterizedTest
    @ValueSource(strings = {"config.json", "docker/config.json", ".docker/compose.yaml", ".claude/settings.json",
            "changes/nommer-un-mot-de-passe/design.md", "changes/nommer-un-mot-de-passe/.openspec.yaml",
            "docs/service-account.md", "docs/kubeconfig.md", "docs/lire-l-identifiant-du-snapshot.md",
            "changes/segmenter-les-identifiants/design.md", "changes/separer-le-jeton-de-la-ci/tasks.md",
            "terraform/main.tf.json", "gradle/libs.versions.toml", "authentication.json"})
    void aPageAboutOneOfTheseSubjectsIsAdmitted(String path) {
        assertFalse(DocumentAdmission.secretNamed(path), path);
    }

    @Test
    void theVerdictDoesNotDependOnTheLanguageOfTheHost() {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertTrue(DocumentAdmission.secretNamed("CREDENTIALS.JSON"));
            assertTrue(DocumentAdmission.secretNamed("API_KEY/BASE.INI"));
            assertTrue(DocumentAdmission.inScope(DocumentScope.CONFIGURATION, "LOG.PROPERTIES"));
            assertEquals("configuration", DocumentScope.CONFIGURATION.wireName());
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    void aScopeIsNamedExactly() {
        assertEquals(Optional.of(DocumentScope.DOCUMENTATION), DocumentScope.ofWireName("documentation"));
        assertEquals(Optional.of(DocumentScope.CONFIGURATION), DocumentScope.ofWireName("configuration"));
        assertEquals(Optional.empty(), DocumentScope.ofWireName("all"));
        assertEquals(Optional.empty(), DocumentScope.ofWireName("DOCUMENTATION"));
        assertEquals(Optional.empty(), DocumentScope.ofWireName(null));
    }
}
