package com.campusbridge.discovery.service;

import com.campusbridge.discovery.dto.view.HomeRecommendationsView;
import java.util.UUID;

public interface HomeService {
    HomeRecommendationsView getRecommendations(UUID userId);
}
