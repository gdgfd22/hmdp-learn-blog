package com.hmdp.recommendation.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class WebDiscovery {
    private boolean available;
    private String summary;
    private List<WebSource> sources = new ArrayList<>();
}
