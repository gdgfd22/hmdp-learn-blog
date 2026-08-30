package com.hmdp.recommendation.campus.graph;

import com.hmdp.recommendation.campus.dto.CampusDish;
import com.hmdp.recommendation.campus.dto.CampusGraphStats;
import com.hmdp.recommendation.campus.dto.CampusStall;
import lombok.extern.slf4j.Slf4j;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Component
public class Neo4jCampusGraphGateway {

    private static final Map<String, List<String>> CONCEPTS = new HashMap<>();

    static {
        CONCEPTS.put("海鲜", Arrays.asList("海鲜", "虾", "虾仁", "鱼", "鱿鱼", "贝类", "软体动物"));
        CONCEPTS.put("乳制品", Arrays.asList("乳制品", "牛奶", "酸奶", "奶油", "乳糖"));
        CONCEPTS.put("花生", Arrays.asList("花生", "花生酱"));
        CONCEPTS.put("辣椒", Arrays.asList("辣椒", "麻辣", "香辣", "辣味"));
        CONCEPTS.put("麸质", Arrays.asList("麸质", "小麦", "面条", "面粉", "面皮"));
    }

    private final boolean enabled;
    private final Driver driver;

    public Neo4jCampusGraphGateway(@Value("${hmdp.ai.campus.neo4j.enabled:true}") boolean enabled,
                                   @Value("${hmdp.ai.campus.neo4j.uri:bolt://127.0.0.1:7687}") String uri,
                                   @Value("${hmdp.ai.campus.neo4j.username:neo4j}") String username,
                                   @Value("${hmdp.ai.campus.neo4j.password:campus-food-demo}") String password) {
        this.enabled = enabled;
        this.driver = enabled ? GraphDatabase.driver(uri, AuthTokens.basic(username, password)) : null;
    }

    public boolean isAvailable() {
        if (!enabled || driver == null) return false;
        try {
            driver.verifyConnectivityAsync().toCompletableFuture().get(2, TimeUnit.SECONDS);
            return true;
        } catch (Exception exception) {
            log.debug("Neo4j is unavailable; recommendation will use the in-memory graph: {}", exception.getMessage());
            return false;
        }
    }

    public void synchronize(List<CampusStall> stalls) {
        if (!isAvailable()) return;
        try (Session session = driver.session()) {
            session.writeTransaction(tx -> {
                tx.run("CREATE CONSTRAINT campus_name IF NOT EXISTS FOR (c:Campus) REQUIRE c.name IS UNIQUE");
                tx.run("CREATE CONSTRAINT stall_id IF NOT EXISTS FOR (s:Stall) REQUIRE s.id IS UNIQUE");
                tx.run("CREATE CONSTRAINT dish_id IF NOT EXISTS FOR (d:Dish) REQUIRE d.id IS UNIQUE");
                return null;
            });
            for (CampusStall stall : stalls) {
                session.writeTransaction(tx -> {
                    tx.run("MERGE (c:Campus {name:$campus}) "
                                    + "MERGE (k:Canteen {campus:$campus,name:$canteen}) "
                                    + "MERGE (s:Stall {id:$stallId}) "
                                    + "SET s.name=$stallName,s.floor=$floor,s.tags=$stallTags,s.confidence=$confidence "
                                    + "MERGE (c)-[:HAS_CANTEEN]->(k) MERGE (k)-[:HAS_STALL]->(s) "
                                    + "WITH s UNWIND $stallTags AS tag MERGE (t:Tag {name:tag}) MERGE (s)-[:HAS_TAG]->(t)",
                            Values.parameters("campus", stall.getCampusName(), "canteen", stall.getCanteenName(),
                                    "stallId", stall.getId(), "stallName", stall.getName(), "floor", stall.getFloor(),
                                    "stallTags", stall.getTags(), "confidence", stall.getConfidence()));
                    return null;
                });
                for (CampusDish dish : stall.getDishes()) synchronizeDish(session, stall, dish);
            }
        }
    }

    public Set<Long> findEligibleDishIds(String campusName, Long maxPrice, List<String> avoidIngredients) {
        if (!isAvailable()) return Collections.emptySet();
        List<String> avoidTerms = expand(avoidIngredients);
        String cypher = "MATCH (:Campus {name:$campus})-[:HAS_CANTEEN]->(:Canteen)-[:HAS_STALL]->"
                + "(s:Stall)-[:SERVES]->(d:Dish) "
                + "WHERE d.available=true AND ($maxPrice IS NULL OR d.price <= $maxPrice) "
                + "AND NONE(term IN $avoidTerms WHERE ANY(value IN d.searchTerms "
                + "WHERE toLower(value) CONTAINS toLower(term))) RETURN DISTINCT d.id AS dishId";
        try (Session session = driver.session()) {
            List<Record> records = session.readTransaction(tx -> tx.run(cypher,
                    Values.parameters("campus", campusName, "maxPrice", maxPrice,
                            "avoidTerms", avoidTerms)).list());
            return records.stream().map(record -> record.get("dishId").asLong())
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
    }

    public CampusGraphStats readStats() {
        try (Session session = driver.session()) {
            return session.readTransaction(tx -> new CampusGraphStats()
                    .setNodeCount(tx.run("MATCH (n) RETURN count(n) AS value").single().get("value").asInt())
                    .setRelationCount(tx.run("MATCH ()-[r]->() RETURN count(r) AS value").single().get("value").asInt())
                    .setStallCount(countLabel(tx.run("MATCH (n:Stall) RETURN count(n) AS value").single()))
                    .setDishCount(countLabel(tx.run("MATCH (n:Dish) RETURN count(n) AS value").single()))
                    .setIngredientCount(countLabel(tx.run("MATCH (n:Ingredient) RETURN count(n) AS value").single()))
                    .setAllergenCount(countLabel(tx.run("MATCH (n:Allergen) RETURN count(n) AS value").single()))
                    .setTagCount(countLabel(tx.run("MATCH (n:Tag) RETURN count(n) AS value").single())));
        }
    }

    private int countLabel(Record record) {
        return record.get("value").asInt();
    }

    private void synchronizeDish(Session session, CampusStall stall, CampusDish dish) {
        List<String> searchTerms = new ArrayList<>();
        searchTerms.add(dish.getName());
        searchTerms.addAll(dish.getAliases());
        searchTerms.addAll(dish.getTags());
        searchTerms.addAll(dish.getIngredients());
        searchTerms.addAll(dish.getAllergens());
        session.writeTransaction(tx -> {
            tx.run("MATCH (s:Stall {id:$stallId}) MERGE (d:Dish {id:$dishId}) "
                            + "SET d.name=$name,d.price=$price,d.available=$available,d.tags=$tags,"
                            + "d.ingredients=$ingredients,d.allergens=$allergens,d.searchTerms=$searchTerms "
                            + "MERGE (s)-[:SERVES]->(d) "
                            + "WITH d UNWIND $tags AS tag MERGE (t:Tag {name:tag}) MERGE (d)-[:HAS_TAG]->(t)",
                    Values.parameters("stallId", stall.getId(), "dishId", dish.getId(), "name", dish.getName(),
                            "price", dish.getPrice(), "available", dish.isAvailable(), "tags", dish.getTags(),
                            "ingredients", dish.getIngredients(), "allergens", dish.getAllergens(),
                            "searchTerms", searchTerms));
            for (String ingredient : dish.getIngredients()) {
                tx.run("MATCH (d:Dish {id:$dishId}) MERGE (i:Ingredient {name:$name}) MERGE (d)-[:CONTAINS]->(i)",
                        Values.parameters("dishId", dish.getId(), "name", ingredient));
            }
            for (String allergen : dish.getAllergens()) {
                tx.run("MATCH (d:Dish {id:$dishId}) MERGE (a:Allergen {name:$name}) MERGE (d)-[:HAS_ALLERGEN]->(a)",
                        Values.parameters("dishId", dish.getId(), "name", allergen));
            }
            return null;
        });
    }

    private List<String> expand(List<String> concepts) {
        if (concepts == null) return Collections.emptyList();
        Set<String> terms = new LinkedHashSet<>();
        for (String concept : concepts) terms.addAll(CONCEPTS.getOrDefault(concept, Collections.singletonList(concept)));
        return new ArrayList<>(terms);
    }

    @PreDestroy
    public void close() {
        if (driver != null) driver.close();
    }
}
