package com.campusbridge.discovery.service;

import com.campusbridge.discovery.dto.view.HomeRecommendationsView;

public interface HomeService {
    HomeRecommendationsView getRecommendations(Long userId);
}
