package com.hmdp.recommendation;

import com.hmdp.recommendation.dto.FoodPreference;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PreferenceInterpretation {
    private FoodPreference preference;
    private String source;
}
