package com.campusbridge.core.chat.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.FieldValidationException;
import com.campusbridge.core.chat.dto.query.MessageQuery;
import com.campusbridge.core.chat.dto.request.CreateConversationRequest;
import com.campusbridge.core.chat.dto.request.MessageContext;
import com.campusbridge.core.chat.dto.request.SendMessageRequest;
import com.campusbridge.core.chat.dto.view.ConversationView;
import com.campusbridge.core.chat.dto.view.MessagePage;
import com.campusbridge.core.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.core.common.dto.view.UnreadCountView;
import com.campusbridge.core.chat.dto.view.MessageView;
import com.campusbridge.core.chat.service.ConversationService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
public class ConversationController {
    private final ConversationService conversationService;

    @GetMapping
    public ApiResponse<PagedResult<ConversationView>> listConversations(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(conversationService.listConversations(
                principal.getUserId(), query.getPage(), query.getSize()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ConversationView> createConversation(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateConversationRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(conversationService.createConversation(currentUserId, request));
    }

    @GetMapping("/{conversationId}/messages")
    public ApiResponse<MessagePage> listMessages(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long conversationId,
            @Valid @ModelAttribute MessageQuery query) {
        if (query.getBeforeId() != null && query.getAfterId() != null) {
            throw new FieldValidationException("afterId", "beforeId 和 afterId 只能提供一个");
        }
        return ApiResponse.success(conversationService.listMessages(
                principal.getUserId(), conversationId, query.getBeforeId(), query.getAfterId(), query.getSize()));
    }

    @PostMapping(value = "/{conversationId}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MessageView> sendMessage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long conversationId,
            @Valid @RequestBody SendMessageRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(
                conversationService.sendMessage(currentUserId, conversationId, request));
    }

    @PostMapping(value = "/{conversationId}/messages/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MessageView> sendImageMessage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long conversationId,
            @RequestPart("file") MultipartFile file,
            @Valid @RequestPart(value = "context", required = false) MessageContext context) {
        return ApiResponse.success(conversationService.sendImageMessage(
                principal.getUserId(), conversationId, file, context));
    }

    @GetMapping("/{conversationId}/messages/{messageId}/image")
    public ResponseEntity<Resource> readMessageImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long conversationId,
            @PathVariable @Positive Long messageId) {
        return conversationService.readImage(principal.getUserId(), conversationId, messageId).toResponse();
    }

    @PostMapping("/read-all")
    public ApiResponse<ReadAllConversationsView> markAllConversationsRead(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(conversationService.markAllConversationsRead(currentUserId));
    }

    @GetMapping("/unread-count")
    public ApiResponse<UnreadCountView> getUnreadSummary(@AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(conversationService.getUnreadSummary(currentUserId));
    }

    @PostMapping("/{conversationId}/read")
    public ApiResponse<ConversationView> markConversationRead(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long conversationId) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(
                conversationService.markConversationRead(currentUserId, conversationId));
    }
}
