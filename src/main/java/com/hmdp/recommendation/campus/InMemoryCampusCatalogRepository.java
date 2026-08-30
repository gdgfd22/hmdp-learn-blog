package com.hmdp.recommendation.campus;

import cn.hutool.core.util.StrUtil;
import com.hmdp.recommendation.campus.dto.CampusContributionReceipt;
import com.hmdp.recommendation.campus.dto.CampusContributionRequest;
import com.hmdp.recommendation.campus.dto.CampusDemoDataset;
import com.hmdp.recommendation.campus.dto.CampusDish;
import com.hmdp.recommendation.campus.dto.CampusStall;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Repository
public class InMemoryCampusCatalogRepository implements CampusCatalogRepository {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String defaultCampusName;
    private final List<CampusStall> demoStalls;
    private final AtomicLong contributionId = new AtomicLong(1000);
    private final ConcurrentMap<Long, CampusContributionRequest> pendingContributions = new ConcurrentHashMap<>();

    public InMemoryCampusCatalogRepository(ObjectMapper objectMapper,
                                           @Value("${hmdp.ai.campus.default-name:示例大学}") String defaultCampusName) {
        this.defaultCampusName = StrUtil.blankToDefault(defaultCampusName, "示例大学");
        this.demoStalls = loadDemoStalls(objectMapper);
    }

    @Override
    public List<CampusStall> findStalls(String campusName) {
        String actualCampusName = StrUtil.blankToDefault(campusName, defaultCampusName);
        return demoStalls.stream()
                .map(stall -> copyForCampus(stall, actualCampusName))
                .collect(Collectors.toList());
    }

    @Override
    public CampusContributionReceipt saveContribution(CampusContributionRequest request, String identity) {
        long id = contributionId.incrementAndGet();
        pendingContributions.put(id, request);
        return new CampusContributionReceipt()
                .setId(id)
                .setStatus("PENDING_REVIEW")
                .setSubmittedAt(LocalDateTime.now().format(TIME_FORMATTER))
                .setMessage("投稿已保存到待审核区，审核通过前不会参与推荐");
    }

    private List<CampusStall> loadDemoStalls(ObjectMapper objectMapper) {
        try {
            CampusDemoDataset dataset = objectMapper.readValue(
                    new ClassPathResource("demo/campus-food-catalog.json").getInputStream(),
                    CampusDemoDataset.class);
            if (dataset.getStalls() == null || dataset.getStalls().isEmpty()) {
                throw new IllegalStateException("校园菜品模拟数据集为空");
            }
            return Collections.unmodifiableList(dataset.getStalls());
        } catch (IOException e) {
            throw new IllegalStateException("无法加载校园菜品模拟数据集", e);
        }
    }

    private CampusStall copyForCampus(CampusStall source, String campusName) {
        return new CampusStall()
                .setId(source.getId())
                .setCampusName(campusName)
                .setCanteenName(source.getCanteenName())
                .setFloor(source.getFloor())
                .setName(source.getName())
                .setBusinessHours(source.getBusinessHours())
                .setTags(new ArrayList<>(source.getTags()))
                .setDishes(source.getDishes().stream().map(this::copyDish).collect(Collectors.toList()))
                .setSourceType(source.getSourceType())
                .setSourceTitle(source.getSourceTitle())
                .setSourceUrl(source.getSourceUrl())
                .setConfidence(source.getConfidence())
                .setLastVerifiedAt(source.getLastVerifiedAt())
                .setSimulated(true);
    }

    private CampusDish copyDish(CampusDish source) {
        return new CampusDish()
                .setId(source.getId())
                .setName(source.getName())
                .setAliases(new ArrayList<>(source.getAliases()))
                .setPrice(source.getPrice())
                .setTags(new ArrayList<>(source.getTags()))
                .setIngredients(new ArrayList<>(source.getIngredients()))
                .setAllergens(new ArrayList<>(source.getAllergens()))
                .setCaloriesKcal(source.getCaloriesKcal())
                .setProteinGrams(source.getProteinGrams())
                .setUpdatedAt(source.getUpdatedAt())
                .setAvailable(source.isAvailable());
    }
}
