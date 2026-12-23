package com.minos.api;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ARCH-0064: the version 1 of {@link ProviderPlatformApi} is what a third party compiled against. A method or a DTO
 * component removed, renamed, reordered or retyped breaks it, and so does an engine or adapter type in a signature.
 */
class ProviderPlatformApiContractTest {

    private static final List<String> PUBLIC_PREFIXES = List.of("java.", "com.minos.api.");

    @Test
    void theContractVersionIsExplicitAndReturnedByDefault() {
        assertEquals("1", ProviderPlatformApi.CONTRACT_VERSION);
        assertEquals("1", new EmptyPlatform().contractVersion());
    }

    @Test
    void theMethodsOfVersionOneKeepTheirSignature() {
        Map<String, String> signatures = new TreeMap<>();
        for (Method method : publicMethods()) {
            signatures.put(method.getName() + Arrays.toString(method.getParameterTypes()),
                    method.getGenericReturnType().getTypeName() + " throws "
                            + Arrays.stream(method.getExceptionTypes()).map(Class::getSimpleName).toList());
        }

        String dto = ProviderPlatformApi.ProviderDto.class.getTypeName();
        assertEquals(new TreeMap<>(Map.of(
                "contractVersion[]", "java.lang.String throws []",
                "listProviders[]", "java.util.List<" + dto + "> throws [MinosApiException]",
                "getProvider[class java.lang.String]", dto + " throws [MinosApiException]")), signatures);
    }

    @Test
    void theProviderDtoKeepsItsComponentsInOrder() {
        List<String> components = Arrays.stream(ProviderPlatformApi.ProviderDto.class.getRecordComponents())
                .map(component -> component.getName() + ": " + component.getGenericType().getTypeName()).toList();

        assertEquals(List.of(
                "id: java.lang.String",
                "version: java.lang.String",
                "languages: java.util.List<java.lang.String>",
                "buildSystems: java.util.List<java.lang.String>",
                "capabilities: java.util.Map<java.lang.String, java.lang.String>",
                "conformanceScorePercent: int",
                "limitations: java.util.List<java.lang.String>",
                "runtimeState: java.lang.String",
                "runtimeDiagnostics: java.util.List<java.lang.String>"), components);
    }

    @Test
    void noSignatureOrDtoComponentNamesATypeOutsideThePublicApi() {
        Stream<Type> signatures = publicMethods().stream().flatMap(method -> Stream.of(
                Stream.of(method.getGenericReturnType()),
                Arrays.stream(method.getGenericParameterTypes()),
                Arrays.stream(method.getGenericExceptionTypes())).flatMap(types -> types));
        Stream<Type> components = Arrays.stream(ProviderPlatformApi.class.getDeclaredClasses())
                .filter(Class::isRecord)
                .flatMap(type -> Arrays.stream(type.getRecordComponents()))
                .map(RecordComponent::getGenericType);

        Stream.concat(signatures, components)
                .flatMap(type -> Arrays.stream(type.getTypeName().split("[<>,\\s\\[\\]]+")))
                .filter(name -> name.contains("."))
                .forEach(name -> assertTrue(PUBLIC_PREFIXES.stream().anyMatch(name::startsWith),
                        () -> "the provider API leaks " + name));
    }

    @Test
    void aProviderWithoutIdentifierOrVersionIsRefused() {
        for (String blank : new String[]{null, "", " "}) {
            assertEquals("id must not be blank", refusal(blank, "1.0"));
            assertEquals("version must not be blank", refusal("provider", blank));
        }
    }

    private static List<Method> publicMethods() {
        return Arrays.stream(ProviderPlatformApi.class.getDeclaredMethods())
                .filter(method -> !method.isSynthetic()).toList();
    }

    private static String refusal(String id, String version) {
        return assertThrows(IllegalArgumentException.class, () -> new ProviderPlatformApi.ProviderDto(
                id, version, List.of(), List.of(), Map.of(), 0, List.of(), "READY", List.of())).getMessage();
    }

    /** The smallest implementation a third party can write: it inherits the version of the contract. */
    private static final class EmptyPlatform implements ProviderPlatformApi {
        @Override
        public List<ProviderDto> listProviders() {
            return List.of();
        }

        @Override
        public ProviderDto getProvider(String providerId) {
            throw new UnsupportedOperationException(providerId);
        }
    }
}
