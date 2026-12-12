package com.campusbridge.discovery;

import com.campusbridge.discovery.controller.ContentController;
import com.campusbridge.discovery.enums.ContentItemType;
import com.campusbridge.discovery.enums.ContentSort;
import com.campusbridge.discovery.dto.query.ContentQuery;
import com.campusbridge.discovery.service.ContentService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ContentControllerTest {
    @Test
    void commaSeparatedTypesAndFiltersBindToEnums() throws Exception {
        ContentService service = mock(ContentService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new ContentController(service)).build();

        mvc.perform(get("/content").param("itemTypes", "POST,TASK")
                        .param("keyword", "资料").param("sortBy", "DEADLINE"))
                .andExpect(status().isOk());

        var capture = ArgumentCaptor.forClass(ContentQuery.class);
        verify(service).listContent(capture.capture(), any());
        var query = capture.getValue();
        assertThat(query.getItemTypes()).isEqualTo(Set.of(ContentItemType.POST, ContentItemType.TASK));
        assertThat(query.getKeyword()).isEqualTo("资料");
        assertThat(query.getSortBy()).isEqualTo(ContentSort.DEADLINE);
        assertThat(query.getPage()).isEqualTo(1);
        assertThat(query.getSize()).isEqualTo(20);
    }

    @Test
    void unknownFilterValuesAreRejectedBeforeCallingService() throws Exception {
        ContentService service = mock(ContentService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new ContentController(service)).build();

        for (String parameter : Set.of("itemTypes", "sortBy", "category", "rewardType", "followingOnly")) {
            mvc.perform(get("/content").param(parameter, "UNKNOWN"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/content").param("page", "0").param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/content").param("campus", "校".repeat(51)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
