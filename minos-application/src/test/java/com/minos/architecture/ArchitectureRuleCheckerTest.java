package com.minos.architecture;

import com.minos.architecture.ArchitectureCheckReport.Verdict;
import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.architecture.ArchitectureViolation.Type;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a module graph breaks among the rules of the operator, and what the verdict may say. */
class ArchitectureRuleCheckerTest {

    private static final ArchitectureRules ACYCLIC = new ArchitectureRules(List.of(), true);

    @Test
    void aForbiddenDependencyOfTheGraphIsAViolationWithItsCountAndItsSample() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("packages/api", "packages/db")
                .dependencies("packages/api", "packages/db", 7).check(forbid("packages/api", "packages/db"));

        assertEquals(List.of(new ArchitectureViolation(Type.FORBIDDEN_DEPENDENCY, List.of("packages/api", "packages/db"), 7,
                IntStream.rangeClosed(1, 5).mapToObj(index -> "rel:packages/api>packages/db#" + index).toList())),
                report.violations());
        assertEquals(Verdict.VIOLATIONS, report.verdict());
        assertEquals(1, report.rulesChecked());
        assertEquals(ModuleGraphFixture.PROJECT_ID.toString(), report.projectId());
        assertEquals(ModuleGraphFixture.SNAPSHOT_ID, report.snapshotId());
    }

    @Test
    void aForbiddenDependencyInTheOtherDirectionIsNotAViolation() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("packages/api", "packages/db")
                .dependency("packages/api", "packages/db").check(forbid("packages/db", "packages/api"));

        assertEquals(List.of(), report.violations());
        assertEquals(Verdict.NO_VIOLATION_OBSERVED, report.verdict());
    }

    /** The root module has the empty relative path, as {@code minos architecture --format json} renders it. */
    @Test
    void theRootModuleIsNamedByItsEmptyPath() {
        assertEquals(List.of("packages/api", ""), ModuleGraphFixture.of("", "packages/api")
                .dependency("packages/api", "").check(forbid("packages/api", "")).violations().getFirst().modules());
    }

    @Test
    void theViolationsFollowTheOrderOfTheRules() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("a", "b", "c")
                .dependency("a", "b").dependency("b", "c").dependency("c", "a")
                .check(new ArchitectureRules(List.of(new ForbiddenDependency("c", "a"), new ForbiddenDependency("a", "c"),
                        new ForbiddenDependency("a", "b")), true));

        assertEquals(List.of(List.of("c", "a"), List.of("a", "b"), List.of("a", "b", "c")),
                report.violations().stream().map(ArchitectureViolation::modules).toList());
        assertEquals(4, report.rulesChecked());
    }

    @Test
    void twoModulesInACycleAreOneViolationWithTheirDependencies() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("a", "b", "c")
                .dependencies("b", "a", 2).dependencies("a", "b", 3).dependency("a", "c").check(ACYCLIC);

        assertEquals(1, report.violations().size());
        ArchitectureViolation cycle = report.violations().getFirst();
        assertEquals(Type.MODULE_CYCLE, cycle.type());
        assertEquals(List.of("a", "b"), cycle.modules());
        assertEquals(5, cycle.dependencyCount(), "the dependency that leaves the cycle is not counted");
        assertEquals(List.of("rel:a>b#1", "rel:b>a#1"), cycle.sampleDependencyIds(), "one proof for each edge");
    }

    @Test
    void anAcyclicGraphHasNoCycleViolation() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("a", "b", "c", "d")
                .dependency("a", "b").dependency("b", "c").dependency("a", "c").dependency("d", "b").check(ACYCLIC);

        assertEquals(List.of(), report.violations());
        assertEquals(1, report.rulesChecked());
    }

    @Test
    void aCycleIsNotReportedWithoutTheRule() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("a", "b").dependency("a", "b").dependency("b", "a")
                .check(new ArchitectureRules(List.of(), false));

        assertEquals(List.of(), report.violations());
        assertEquals(0, report.rulesChecked());
        assertEquals(Verdict.NO_VIOLATION_OBSERVED, report.verdict());
    }

    @Test
    void aCycleOfThreeModulesIsOneViolation() {
        assertEquals(List.of(List.of("a", "b", "c")), cycles(ModuleGraphFixture.of("a", "b", "c")
                .dependency("a", "b").dependency("b", "c").dependency("c", "a")));
    }

    /** Two circuits that share a module are one component; two separate components are two violations, in order. */
    @Test
    void eachStronglyConnectedComponentIsOneViolation() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("y", "x", "c", "b", "a")
                .dependency("a", "b").dependency("b", "a").dependency("b", "c").dependency("c", "b")
                .dependency("c", "x").dependency("x", "y").dependency("y", "x").check(ACYCLIC);

        assertEquals(List.of(
                new ArchitectureViolation(Type.MODULE_CYCLE, List.of("a", "b", "c"), 4,
                        List.of("rel:a>b#1", "rel:b>a#1", "rel:b>c#1", "rel:c>b#1")),
                new ArchitectureViolation(Type.MODULE_CYCLE, List.of("x", "y"), 2, List.of("rel:x>y#1", "rel:y>x#1"))),
                report.violations(), "the dependency from one cycle to the other belongs to none");
    }

    /** The count is complete, the proofs are not: five at most. */
    @Test
    void theProofsOfALongCycleAreBoundedAndItsCountIsNot() {
        List<String> proofs = List.of("rel:a>b#1", "rel:b>c#1", "rel:c>d#1", "rel:d>e#1");

        ArchitectureViolation five = ModuleGraphFixture.of("a", "b", "c", "d", "e")
                .dependency("a", "b").dependency("b", "c").dependency("c", "d").dependency("d", "e")
                .dependency("e", "a").check(ACYCLIC).violations().getFirst();
        assertEquals(5, five.dependencyCount());
        assertEquals(Stream.concat(proofs.stream(), Stream.of("rel:e>a#1")).toList(), five.sampleDependencyIds());

        ArchitectureViolation six = ModuleGraphFixture.of("a", "b", "c", "d", "e", "f")
                .dependency("a", "b").dependency("b", "c").dependency("c", "d").dependency("d", "e")
                .dependency("e", "f").dependency("f", "a").check(ACYCLIC).violations().getFirst();
        assertEquals(6, six.dependencyCount());
        assertEquals(Stream.concat(proofs.stream(), Stream.of("rel:e>f#1")).toList(), six.sampleDependencyIds());
    }

    @Test
    void aLongCycleIsFoundWithoutRecursion() {
        int size = 20_000;
        List<String> modules = IntStream.range(0, size).mapToObj(index -> "m%05d".formatted(index)).toList();
        Map<String, List<String>> successors = new LinkedHashMap<>();
        for (int index = 0; index < size; index++) {
            successors.put(modules.get(index), List.of(modules.get((index + 1) % size)));
        }

        assertEquals(List.of(modules), ModuleCycles.find(successors));
    }

    @Test
    void theLimitationsAndTheUnassignedDependenciesOfTheGraphAreRepeated() {
        ArchitectureCheckReport report = ModuleGraphFixture.of("a", "b").occurrenceReference("a", "b")
                .unassignedDependency("a").check(forbid("a", "b"));

        assertEquals(List.of("OCCURRENCE_REFERENCES_NOT_PROJECTED"), report.limitations());
        assertEquals(1, report.unassignedDependencyCount());
        assertEquals(Verdict.NO_VIOLATION_OBSERVED, report.verdict());
    }

    @Test
    void aRuleOnAModuleThatTheProjectDoesNotHaveIsRefusedAndNamed() {
        ModuleGraphFixture project = ModuleGraphFixture.of("packages/api", "packages/db")
                .dependency("packages/api", "packages/db");

        for (ArchitectureRules rules : List.of(forbid("packages/web", "packages/db"), forbid("packages/api", "packages/web"),
                new ArchitectureRules(List.of(new ForbiddenDependency("packages/api", "packages/db"),
                        new ForbiddenDependency("packages/web", "packages/api")), true))) {
            assertEquals("no module of the project has this relative path: \"packages/web\"",
                    assertThrows(ArchitectureRulesException.class, () -> project.check(rules)).getMessage());
        }
    }

    /** A path is compared as it is rendered: nothing is guessed from another spelling. */
    @Test
    void anotherSpellingOfAModulePathIsAnUnknownModule() {
        ModuleGraphFixture project = ModuleGraphFixture.of("", "packages/api");
        for (String spelling : List.of("packages\\api", "./packages/api", "packages/api/", "Packages/api", ".", " ")) {
            ArchitectureRules rules = forbid(spelling, "packages/api");
            assertTrue(assertThrows(ArchitectureRulesException.class, () -> project.check(rules), spelling)
                    .getMessage().startsWith("no module of the project has this relative path: "), spelling);
        }
    }

    private static List<List<String>> cycles(ModuleGraphFixture project) {
        return project.check(ACYCLIC).violations().stream().map(ArchitectureViolation::modules).toList();
    }

    private static ArchitectureRules forbid(String from, String to) {
        return new ArchitectureRules(List.of(new ForbiddenDependency(from, to)), false);
    }
}
