package com.campusbridge.core.discovery.service;

import com.campusbridge.core.discovery.dto.view.HomeRecommendationsView;

public interface HomeService {
    HomeRecommendationsView getRecommendations(Long userId);
}
