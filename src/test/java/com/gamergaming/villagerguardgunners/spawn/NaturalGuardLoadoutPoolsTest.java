package com.gamergaming.villagerguardgunners.spawn;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Stream;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

final class NaturalGuardLoadoutPoolsTest {

    @Test
    void parsesStrictWeightedPoolFormat() {
        ResourceLocation poolId = id("example", "guards/standard");
        NaturalGuardLoadoutPool pool = NaturalGuardLoadoutPools.parsePool(
                poolId,
                json("""
                        {
                          "format": 1,
                          "entries": [
                            {"gun": "tacz:glock_17", "weight": 3},
                            {"gun": "example:service_rifle", "weight": 2}
                          ]
                        }
                        """));

        assertAll(
                () -> assertEquals(poolId, pool.id()),
                () -> assertEquals(NaturalGuardLoadoutFormat.LEGACY_VERSION, pool.format()),
                () -> assertEquals(2, pool.entries().size()),
                () -> assertEquals(5, pool.totalWeight()),
                () -> assertEquals(id("tacz", "glock_17"), pool.select(0).gunId()),
                () -> assertEquals(id("tacz", "glock_17"), pool.select(2).gunId()),
                () -> assertEquals(id("example", "service_rifle"), pool.select(3).gunId()));
    }

    @Test
    void rejectsAmbiguousOrMalformedPoolDocuments() {
        ResourceLocation poolId = id("test", "invalid");

        assertAll(
                () -> assertThrows(
                        JsonParseException.class,
                        () -> NaturalGuardLoadoutPools.parsePool(poolId, json("[]"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, "{\"entries\": []}")),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, "{\"format\": 5, \"entries\": []}")),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId,
                                "{\"format\": 1, \"entries\": [], \"replace\": true}")),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, "{\"format\": 1, \"entries\": {}}")),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> parse(poolId, "{\"format\": 1, \"entries\": []}")));
    }

    @Test
    void parsesEveryFormatTwoConditionAndNormalizesRepeatedGunEntries() {
        ResourceLocation poolId = id("example", "conditional");
        NaturalGuardLoadoutPool pool = parse(poolId, """
                {
                  "format": 2,
                  "entries": [
                    {"gun": "tacz:glock_17", "weight": 4},
                    {
                      "gun": "tacz:glock_17",
                      "weight": 2,
                      "conditions": {
                        "dimensions": {
                          "include": ["minecraft:overworld"],
                          "exclude": ["minecraft:the_nether"]
                        },
                        "biomes": {
                          "include": ["#example:is_desert"],
                          "exclude": ["example:desert_oasis"]
                        },
                        "structures": {
                          "include": ["#example:villages"]
                        },
                        "difficulties": ["hard"],
                        "spawn_sources": ["structure"],
                        "raid": "active",
                        "required_guard_tags": ["vgg_elite"],
                        "excluded_guard_tags": ["vgg_unarmed"]
                      }
                    }
                  ]
                }
                """);
        NaturalGuardLoadoutConditionSpec conditions = pool.entries().get(1).conditions();

        assertAll(
                () -> assertEquals(2, pool.format()),
                () -> assertEquals(6, pool.totalWeight()),
                () -> assertEquals(2, pool.entries().size()),
                () -> assertTrue(pool.entries().get(0).conditions().isUnconditional()),
                () -> assertEquals(
                        Set.of(id("minecraft", "overworld")),
                        conditions.dimensions().include()),
                () -> assertEquals(
                        Set.of(id("minecraft", "the_nether")),
                        conditions.dimensions().exclude()),
                () -> assertEquals(
                        Set.of(NaturalGuardLoadoutConditionSpec.RegistrySelector.tag(
                                id("example", "is_desert"))),
                        conditions.biomes().include()),
                () -> assertEquals(
                        Set.of(NaturalGuardLoadoutConditionSpec.RegistrySelector.exact(
                                id("example", "desert_oasis"))),
                        conditions.biomes().exclude()),
                () -> assertEquals(
                        Set.of(NaturalGuardLoadoutConditionSpec.RegistrySelector.tag(
                                id("example", "villages"))),
                        conditions.structures().include()),
                () -> assertEquals(Set.of(NaturalGuardDifficulty.HARD),
                        conditions.difficulties()),
                () -> assertEquals(Set.of(NaturalGuardSpawnSource.STRUCTURE),
                        conditions.spawnSources()),
                () -> assertEquals(
                        NaturalGuardLoadoutConditionSpec.RaidRequirement.ACTIVE,
                        conditions.raid()),
                () -> assertEquals(Set.of("vgg_elite"), conditions.requiredGuardTags()),
                () -> assertEquals(Set.of("vgg_unarmed"), conditions.excludedGuardTags()),
                () -> assertTrue(pool.hasConditionalEntries()),
                () -> assertTrue(pool.requiresStructureLookup()),
                () -> assertTrue(pool.requiresRaidLookup()),
                () -> assertTrue(pool.requiresGuardTags()));
    }

    @Test
    void formatThreeAddsOnlyOptionalStrictSidearms() {
        ResourceLocation poolId = id("example", "sidearms");
        NaturalGuardLoadoutPool pool = parse(poolId, """
                {
                  "format": 3,
                  "entries": [
                    {
                      "gun": "tacz:m4a1",
                      "sidearm": "tacz:glock_17",
                      "weight": 2,
                      "conditions": {"difficulties": ["hard"]}
                    },
                    {
                      "gun": "tacz:m4a1",
                      "sidearm": "tacz:m1911",
                      "weight": 1,
                      "conditions": {"difficulties": ["hard"]}
                    },
                    {"gun": "tacz:ak47", "weight": 1}
                  ]
                }
                """);

        assertAll(
                () -> assertEquals(NaturalGuardLoadoutFormat.SIDEARM_VERSION, pool.format()),
                () -> assertEquals(id("tacz", "glock_17"),
                        pool.entries().get(0).sidearmId()),
                () -> assertEquals(id("tacz", "m1911"),
                        pool.entries().get(1).sidearmId()),
                () -> assertNull(pool.entries().get(2).sidearmId()),
                () -> assertTrue(pool.hasConditionalEntries()),
                () -> assertThrows(JsonParseException.class,
                        () -> parse(poolId, """
                                {"format": 2, "entries": [
                                  {"gun":"tacz:m4a1","sidearm":"tacz:glock_17","weight":1}
                                ]}
                                """)),
                () -> assertThrows(JsonParseException.class,
                        () -> parse(poolId, """
                                {"format": 3, "entries": [
                                  {"gun":"tacz:m4a1","sidearm":"GLOCK","weight":1}
                                ]}
                                """)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> parse(poolId, """
                                {"format": 3, "entries": [
                                  {"gun":"tacz:m4a1","sidearm":"tacz:glock_17","weight":1},
                                  {"gun":"tacz:m4a1","sidearm":"tacz:glock_17","weight":2}
                                ]}
                                """)));
    }

    @Test
    void formatTwoRejectsMalformedConditionsAndAmbiguousDuplicates() {
        ResourceLocation poolId = id("test", "bad_conditions");

        assertAll(
                () -> assertFormatTwoRejected(poolId, "\"conditions\": []"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"unknown\": true}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"dimensions\": {}}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"dimensions\": {\"include\": []}}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"dimensions\": {\"include\": [\"#minecraft:overworld\"]}}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"biomes\": {\"include\": [\"#\"]}}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"biomes\": {\"include\": [\"example:a\", \"example:a\"]}}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"biomes\": {\"include\": [\"example:a\"], \"exclude\": [\"example:a\"]}}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"difficulties\": [\"HARD\"]}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"spawn_sources\": [\"village\"]}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"raid\": true}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"raid\": \"sometimes\"}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"required_guard_tags\": [\" tag\"]}"),
                () -> assertFormatTwoRejected(poolId,
                        "\"conditions\": {\"required_guard_tags\": [\"same\"], \"excluded_guard_tags\": [\"same\"]}"),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> parse(poolId, """
                                {"format": 2, "entries": [
                                  {"gun": "tacz:glock_17", "weight": 1},
                                  {"gun": "tacz:glock_17", "weight": 2, "conditions": {}}
                                ]}
                                """)),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, """
                                {"format": 1, "entries": [{
                                  "gun": "tacz:glock_17",
                                  "weight": 1,
                                  "conditions": {}
                                }]}
                                """)));
    }

    @Test
    void rejectsMalformedEntriesBeforePublication() {
        ResourceLocation poolId = id("test", "bad_entries");

        assertAll(
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("1"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("{\"gun\": \"tacz:glock_17\", \"weight\": 1, \"chance\": 1}"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("{\"weight\": 1}"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("{\"gun\": \"glock_17\", \"weight\": 1}"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("{\"gun\": \"TaCZ:glock_17\", \"weight\": 1}"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("{\"gun\": \"tacz:glock_17\", \"weight\": 0}"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("{\"gun\": \"tacz:glock_17\", \"weight\": 1.5}"))),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, document("{\"gun\": \"tacz:glock_17\", \"weight\": \"1\"}"))),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> parse(poolId, """
                                {"format": 1, "entries": [
                                  {"gun": "tacz:glock_17", "weight": 1},
                                  {"gun": "tacz:glock_17", "weight": 2}
                                ]}
                                """)),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> parse(poolId, """
                                {"format": 1, "entries": [
                                  {"gun": "tacz:glock_17", "weight": 2147483647},
                                  {"gun": "tacz:m1911", "weight": 1}
                                ]}
                                """)));
    }

    @Test
    void rejectsPoolsAndConditionCollectionsBeyondRuntimeBounds() {
        ResourceLocation poolId = id("test", "oversized");
        String oversizedEntries = IntStream.range(
                        0,
                        NaturalGuardLoadoutFormat.MAX_ENTRIES_PER_POOL + 1)
                .mapToObj(index -> "{\"gun\":\"test:gun_" + index
                        + "\",\"weight\":1}")
                .collect(Collectors.joining(","));
        String oversizedDimensions = IntStream.range(
                        0,
                        NaturalGuardLoadoutFormat.MAX_VALUES_PER_CONDITION_COLLECTION + 1)
                .mapToObj(index -> "\"test:dimension_" + index + "\"")
                .collect(Collectors.joining(","));
        List<NaturalGuardLoadoutPool.Entry> programmaticEntries = IntStream.range(
                        0,
                        NaturalGuardLoadoutFormat.MAX_ENTRIES_PER_POOL + 1)
                .mapToObj(index -> new NaturalGuardLoadoutPool.Entry(
                        id("test", "programmatic_" + index), 1))
                .toList();

        assertAll(
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, "{\"format\":1,\"entries\":["
                                + oversizedEntries + "]}")),
                () -> assertThrows(
                        JsonParseException.class,
                        () -> parse(poolId, "{\"format\":2,\"entries\":[{"
                                + "\"gun\":\"tacz:glock_17\",\"weight\":1,"
                                + "\"conditions\":{\"dimensions\":{\"include\":["
                                + oversizedDimensions + "]}}}]}")),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new NaturalGuardLoadoutPool(poolId, programmaticEntries)));
    }

    @Test
    void semanticFailuresAreIsolatedAndReportedDeterministically() {
        Map<ResourceLocation, JsonElement> prepared = new LinkedHashMap<>();
        prepared.put(id("test", "z_invalid"), json("{\"format\": 1, \"entries\": []}"));
        prepared.put(id("test", "valid"), json(document(
                "{\"gun\": \"tacz:glock_17\", \"weight\": 1}")));
        prepared.put(id("test", "a_invalid"),
                json("{\"format\": 9, \"entries\": [], \"unsafe\\u0085field\": true}"));

        NaturalGuardLoadoutPools.LoadResult result = NaturalGuardLoadoutPools.parseAll(prepared);

        assertAll(
                () -> assertEquals(1, result.pools().size()),
                () -> assertTrue(result.pools().containsKey(id("test", "valid"))),
                () -> assertEquals(2, result.rejected().size()),
                () -> assertEquals(id("test", "a_invalid"), result.rejected().get(0).id()),
                () -> assertTrue(result.rejected().get(0).reason().chars()
                        .noneMatch(Character::isISOControl)),
                () -> assertEquals(id("test", "z_invalid"), result.rejected().get(1).id()),
                () -> assertThrows(
                        UnsupportedOperationException.class,
                        () -> result.pools().clear()),
                () -> assertThrows(
                        UnsupportedOperationException.class,
                        () -> result.rejected().clear()));
    }

    @Test
    void reloadPublishesOneCompleteImmutableReplacementSnapshot() {
        NaturalGuardLoadoutPools listener = new NaturalGuardLoadoutPools();
        ResourceLocation first = id("test", "first");
        ResourceLocation second = id("test", "second");
        ResourceLocation rejected = id("test", "rejected");
        listener.apply(
                prepared(Map.of(first, json(document(
                        "{\"gun\": \"tacz:glock_17\", \"weight\": 1}")))),
                null,
                null);
        Map<ResourceLocation, NaturalGuardLoadoutPool> oldSnapshot = listener.loadedSnapshot();
        NaturalGuardLoadoutReloadSnapshot oldPublication =
                listener.currentReloadSnapshot();

        listener.apply(
                prepared(Map.of(
                        second,
                        json(document(
                                "{\"gun\": \"tacz:m1911\", \"weight\": 2}")),
                        rejected,
                        json("{\"format\": 1, \"entries\": []}"))),
                null,
                null);
        NaturalGuardLoadoutReloadSnapshot current = listener.currentReloadSnapshot();

        assertAll(
                () -> assertEquals(1, oldSnapshot.size()),
                () -> assertTrue(oldSnapshot.containsKey(first)),
                () -> assertEquals(1L, oldPublication.generation()),
                () -> assertTrue(oldPublication.pools().containsKey(first)),
                () -> assertEquals(1, oldPublication.documentCount()),
                () -> assertNull(listener.getLoaded(first)),
                () -> assertEquals(second, listener.getLoaded(second).id()),
                () -> assertEquals(2L, current.generation()),
                () -> assertEquals(2, current.documentCount()),
                () -> assertEquals(
                        new NaturalGuardLoadoutReloadSnapshot.PublishedPool(
                                second,
                                1,
                                1,
                                2),
                        current.publishedPools().get(0)),
                () -> assertEquals(rejected, current.rejectedPools().get(0).id()),
                () -> assertTrue(current.hasRejections()),
                () -> assertThrows(
                        UnsupportedOperationException.class,
                        () -> listener.loadedSnapshot().clear()),
                () -> assertThrows(
                        UnsupportedOperationException.class,
                        () -> current.rejectedPools().clear()));
    }

    @Test
    void publicationSnapshotDefensivelyCopiesAndDeterministicallyOrdersMetadata() {
        ResourceLocation alpha = id("test", "alpha");
        ResourceLocation zulu = id("test", "zulu");
        ResourceLocation rejectedAlpha = id("bad", "alpha");
        ResourceLocation rejectedZulu = id("bad", "zulu");
        Map<ResourceLocation, NaturalGuardLoadoutPool> mutablePools = new LinkedHashMap<>();
        mutablePools.put(zulu, pool(zulu, "tacz:m1911", 3));
        mutablePools.put(alpha, pool(alpha, "tacz:glock_17", 2));
        List<NaturalGuardLoadoutReloadSnapshot.RejectedPool> mutableRejections =
                new ArrayList<>();
        mutableRejections.add(new NaturalGuardLoadoutReloadSnapshot.RejectedPool(
                rejectedZulu,
                "zulu reason"));
        mutableRejections.add(new NaturalGuardLoadoutReloadSnapshot.RejectedPool(
                rejectedAlpha,
                "alpha reason"));

        NaturalGuardLoadoutReloadSnapshot snapshot =
                NaturalGuardLoadoutReloadSnapshot.create(
                        7L,
                        mutablePools,
                        mutableRejections);
        mutablePools.clear();
        mutableRejections.clear();

        assertAll(
                () -> assertEquals(7L, snapshot.generation()),
                () -> assertEquals(List.of(alpha, zulu),
                        snapshot.publishedPools().stream()
                                .map(NaturalGuardLoadoutReloadSnapshot.PublishedPool::id)
                                .toList()),
                () -> assertEquals(List.of(rejectedAlpha, rejectedZulu),
                        snapshot.rejectedPools().stream()
                                .map(NaturalGuardLoadoutReloadSnapshot.RejectedPool::id)
                                .toList()),
                () -> assertEquals(4, snapshot.documentCount()),
                () -> assertThrows(
                        UnsupportedOperationException.class,
                        () -> snapshot.pools().clear()),
                () -> assertThrows(
                        UnsupportedOperationException.class,
                        () -> snapshot.publishedPools().clear()),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> NaturalGuardLoadoutReloadSnapshot.create(
                                -1L,
                                Map.of(),
                                List.of())),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new NaturalGuardLoadoutReloadSnapshot.RejectedPool(
                                rejectedAlpha,
                                "unsafe\nreason")));
    }

    @Test
    void preparedSyntaxFailuresAreRetainedWithSemanticFailures() {
        NaturalGuardLoadoutPools listener = new NaturalGuardLoadoutPools();
        ResourceLocation valid = id("test", "valid");
        ResourceLocation syntaxFailure = id("test", "syntax_failure");
        ResourceLocation semanticFailure = id("test", "semantic_failure");
        NaturalGuardLoadoutPools.PreparedResources prepared =
                new NaturalGuardLoadoutPools.PreparedResources(
                        Map.of(
                                valid,
                                json(document(
                                        "{\"gun\": \"tacz:glock_17\", \"weight\": 1}")),
                                semanticFailure,
                                json("{\"format\": 1, \"entries\": []}")),
                        List.of(new NaturalGuardLoadoutReloadSnapshot.RejectedPool(
                                syntaxFailure,
                                "Malformed JSON")));

        listener.apply(prepared, null, null);
        NaturalGuardLoadoutReloadSnapshot snapshot = listener.currentReloadSnapshot();

        assertAll(
                () -> assertEquals(3, snapshot.documentCount()),
                () -> assertEquals(1, snapshot.publishedPools().size()),
                () -> assertEquals(List.of(semanticFailure, syntaxFailure),
                        snapshot.rejectedPools().stream()
                                .map(NaturalGuardLoadoutReloadSnapshot.RejectedPool::id)
                                .toList()));
    }

    /** Every gun mod's share of a bundled pool follows the same progression, so mixed installs keep it. */
    @Test
    void villageMilitiaIsAnOptInMusketOnlyPool() throws IOException {
        var pool = bundled("village_militia");
        assertEquals(5, pool.entries().size());
        assertEquals(10, pool.entries().stream().mapToInt(NaturalGuardLoadoutPool.Entry::weight).sum());
        assertEquals(java.util.Set.of("musket", "musket_with_bayonet", "musket_with_scope", "blunderbuss", "pistol"),
                java.util.Set.copyOf(guns(pool, "musketmod")));
        for (String name : List.of("easy", "normal", "hard")) {
            assertTrue(guns(bundled(name), "musketmod").isEmpty());
        }
    }

    @Test
    void bundledDifficultyPoolsMatchTheConservativeProgressionForEveryGunMod() throws IOException {
        NaturalGuardLoadoutPool easy = bundled("easy");
        NaturalGuardLoadoutPool normal = bundled("normal");
        NaturalGuardLoadoutPool hard = bundled("hard");
        NaturalGuardLoadoutPool marksman = bundled("watchtower_marksman");
        NaturalGuardLoadoutPool support = bundled("watchtower_support");
        NaturalGuardLoadoutPool breacher = bundled("watchtower_breacher");
        NaturalGuardLoadoutPool demolitions = bundled("watchtower_demolitions");
        List<NaturalGuardLoadoutPool> all =
                List.of(easy, normal, hard, marksman, support, breacher, demolitions);

        assertAll(
                () -> assertEquals(NaturalGuardLoadoutDefaults.EASY_POOL, easy.id()),
                () -> assertEquals(NaturalGuardLoadoutDefaults.NORMAL_POOL, normal.id()),
                () -> assertEquals(NaturalGuardLoadoutDefaults.HARD_POOL, hard.id()),
                () -> assertEquals(3, guns(easy, "tacz").size()),
                () -> assertTrue(guns(easy, "tacz").stream().allMatch(path -> path.matches("glock_17|m1911|p320"))),
                () -> assertTrue(guns(marksman, "tacz").stream().allMatch(path -> path.matches("ai_awp|m700"))),
                () -> assertTrue(guns(support, "tacz").stream().allMatch(path -> path.matches("m249|rpk"))),
                () -> assertTrue(Stream.of(breacher, demolitions).flatMap(pool -> guns(pool, "tacz").stream())
                        .allMatch(path -> path.matches("m870|aa12"))),
                () -> assertTrue(guns(easy, "cgm").stream().allMatch(path -> path.equals("pistol"))),
                () -> assertTrue(guns(easy, "pointblank").stream().allMatch(path -> path.matches("glock17|m1911a1"))),
                () -> assertTrue(guns(marksman, "cgm").stream().allMatch(path -> path.equals("heavy_rifle"))),
                () -> assertTrue(guns(marksman, "pointblank").stream().allMatch(path -> path.matches("l96a1|uar10"))),
                () -> assertTrue(Stream.of(breacher, demolitions).flatMap(pool -> guns(pool, "cgm").stream())
                        .allMatch(path -> path.equals("shotgun"))),
                () -> assertTrue(Stream.of(breacher, demolitions).flatMap(pool -> guns(pool, "pointblank").stream())
                        .allMatch(path -> path.matches("m870|aa12"))),
                () -> assertTrue(all.stream().flatMap(pool -> pool.entries().stream())
                                .allMatch(entry -> List.of("tacz", "cgm", "pointblank")
                                        .contains(entry.gunId().getNamespace())),
                        "Bundled pools may name only supported gun mods"),
                () -> assertTrue(all.stream().flatMap(pool -> pool.entries().stream())
                                .noneMatch(entry -> entry.gunId().getPath()
                                        .matches("bazooka|grenade_launcher|at4|javelin|smaw|m32mgl")),
                        "Bundled pools issue no explosive guns"),
                () -> assertTrue(all.stream().flatMap(pool -> pool.entries().stream())
                                .allMatch(entry -> entry.sidearmId() == null),
                        "Bundled format-1 pools must remain sidearm-free"));
        for (String mod : List.of("tacz", "cgm", "pointblank")) {
            assertAll(mod,
                    () -> assertEquals(10, weight(easy, mod, ".*")),
                    () -> assertEquals(8, weight(normal, mod, ".*")),
                    () -> assertEquals(10, weight(hard, mod, ".*")),
                    // Rifles stay one fifth of the hard pool whichever gun mods are installed.
                    () -> assertEquals(2, weight(hard, mod, "ak47|m4a1|assault_rifle|rifle")),
                    () -> assertEquals(0, weight(easy, mod, "ak47|m4a1|assault_rifle|rifle")),
                    () -> assertEquals(0, weight(normal, mod, "ak47|m4a1|assault_rifle|rifle")));
            for (NaturalGuardLoadoutPool watchtower : List.of(marksman, support, breacher, demolitions)) {
                assertEquals(3, weight(watchtower, mod, ".*"), mod + " " + watchtower.id());
            }
        }
    }

    private static List<String> guns(NaturalGuardLoadoutPool pool, String namespace) {
        return pool.entries().stream()
                .filter(entry -> entry.gunId().getNamespace().equals(namespace))
                .map(entry -> entry.gunId().getPath())
                .toList();
    }

    private static int weight(NaturalGuardLoadoutPool pool, String namespace, String pathPattern) {
        return pool.entries().stream()
                .filter(entry -> entry.gunId().getNamespace().equals(namespace)
                        && entry.gunId().getPath().matches(pathPattern))
                .mapToInt(NaturalGuardLoadoutPool.Entry::weight)
                .sum();
    }

    @Test
    void bundledFallbacksAreBalancedAndContainOnlySupportedItems() throws IOException {
        for (String name : List.of("easy", "normal", "hard")) {
            var file = Path.of(System.getProperty("villagerguardgunners.projectDir"),
                    "src/main/resources/data/villagerguardgunners/natural_guard_loadout_fallbacks", name + ".json");
            var fallback = NaturalGuardLoadoutPools.parsePool(id("villagerguardgunners", name),
                    json(Files.readString(file, StandardCharsets.UTF_8)));
            assertEquals(20, fallback.totalWeight());
            assertEquals(10, weight(fallback, "pillagers_gun", "pistol|assault_rifle|snipers_rifle|shotgun"));
            assertEquals(10, weight(fallback, "musketmod", "pistol|musket|musket_with_bayonet|musket_with_scope|blunderbuss"));
        }
    }

    @Test
    void fallbacksCannotRestoreOmittedEmptyOrInvalidPoolsOrReplaceAnExistingChoice() {
        var key = id("villagerguardgunners", "normal");
        var alternate = Map.of(key, json("{\"format\":1,\"entries\":[{\"gun\":\"musketmod:musket\",\"weight\":1}]}"));
        assertTrue(NaturalGuardLoadoutPools.parseAll(Map.of(), alternate).pools().isEmpty());
        for (var invalid : List.of("{\"format\":1,\"entries\":[]}", "{\"format\":1,\"enabled\":false}")) {
            var result = NaturalGuardLoadoutPools.parseAll(Map.of(key, json(invalid)), alternate);
            assertTrue(result.pools().isEmpty());
            assertEquals(1, result.rejected().size());
        }
        var custom = json("{\"format\":1,\"entries\":[{\"gun\":\"example:custom\",\"weight\":7}]}");
        var selected = NaturalGuardLoadoutPools.parseAll(Map.of(key, custom), alternate).pools().get(key);
        assertEquals(7, weight(selected, "example", "custom"));
    }

    private static NaturalGuardLoadoutPool bundled(String name) throws IOException {
        Path resource = Path.of(
                System.getProperty("villagerguardgunners.projectDir"),
                "src/main/resources/data/villagerguardgunners/natural_guard_loadouts",
                name + ".json");
        return NaturalGuardLoadoutPools.parsePool(
                id("villagerguardgunners", name),
                json(Files.readString(resource, StandardCharsets.UTF_8)));
    }

    private static NaturalGuardLoadoutPool parse(ResourceLocation id, String json) {
        return NaturalGuardLoadoutPools.parsePool(id, json(json));
    }

    private static void assertFormatTwoRejected(
            ResourceLocation poolId,
            String conditionMember) {
        assertThrows(
                RuntimeException.class,
                () -> parse(poolId, "{\"format\": 2, \"entries\": [{"
                        + "\"gun\": \"tacz:glock_17\", \"weight\": 1, "
                        + conditionMember
                        + "}]}"));
    }

    private static NaturalGuardLoadoutPool pool(
            ResourceLocation poolId,
            String gunId,
            int weight) {
        return new NaturalGuardLoadoutPool(
                poolId,
                List.of(new NaturalGuardLoadoutPool.Entry(
                        ResourceLocation.parse(gunId),
                        weight)));
    }

    private static NaturalGuardLoadoutPools.PreparedResources prepared(
            Map<ResourceLocation, JsonElement> parsed) {
        return new NaturalGuardLoadoutPools.PreparedResources(parsed, List.of());
    }

    private static String document(String entry) {
        return "{\"format\": 1, \"entries\": [" + entry + "]}";
    }

    private static JsonElement json(String value) {
        return JsonParser.parseString(value);
    }

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
}
