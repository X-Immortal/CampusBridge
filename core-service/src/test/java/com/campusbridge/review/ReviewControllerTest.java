package com.campusbridge.review;

import com.campusbridge.review.controller.ReviewController;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.support.ControllerTestSupport;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static com.campusbridge.support.TestIds.uid;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReviewControllerTest extends ControllerTestSupport {
    private final ReviewService reviews = mock(ReviewService.class);

    @BeforeEach
    void setUp() {
        setUpMvc(new ReviewController(reviews));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    void reviewRatingMustBeBetweenOneAndFive(int rating) throws Exception {
        assertInvalidPost("/tasks/" + uid(1) + "/reviews", json.writeValueAsString(Map.of("rating", rating)), "rating");
        verifyNoInteractions(reviews);
    }

    @Test
    void reviewRejectsFractionalRating() throws Exception {
        mvc.perform(post("/tasks/" + uid(1) + "/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4.8}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(reviews);
    }
}
