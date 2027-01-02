package com.campusbridge.chat.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.chat.dto.query.MessageQuery;
import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.chat.dto.view.MessagePage;
import com.campusbridge.chat.dto.view.MessageView;
import com.campusbridge.chat.dto.view.ReadAllConversationsView;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.web.UnreadCountView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "私聊")
@RestController
@RequestMapping("/conversations")
@RequiredArgsConstructor
public class ConversationController {
    private final ConversationService conversationService;

    @GetMapping
    @Operation(summary = "分页查询本人会话")
    public ApiResponse<PagedResult<ConversationView>> listConversations(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(conversationService.listConversations(
                principal.getUserId(), query.getPage(), query.getSize()));
    }

    @GetMapping("/{conversationId}")
    @Operation(summary = "读取本人会话详情")
    public ApiResponse<ConversationView> getConversation(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID conversationId) {
        return ApiResponse.success(conversationService.getConversation(principal.getUserId(), conversationId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "创建或打开私聊")
    public ApiResponse<ConversationView> createConversation(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateConversationRequest request) {
        UUID currentUserId = principal.getUserId();
        return ApiResponse.success(conversationService.createConversation(currentUserId, request));
    }

    @GetMapping("/{conversationId}/messages")
    @Operation(summary = "按游标查询会话消息")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<MessagePage> listMessages(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID conversationId,
            @Valid @ModelAttribute MessageQuery query) {
        if (query.getBeforeSequence() != null && query.getAfterSequence() != null) {
            throw new FieldValidationException("afterSequence", "beforeSequence 和 afterSequence 只能提供一个");
        }
        return ApiResponse.success(conversationService.listMessages(
                principal.getUserId(), conversationId, query.getBeforeSequence(), query.getAfterSequence(),
                        query.getSize()));
    }

    @PostMapping(value = "/{conversationId}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "发送文字与引用")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<MessageView> sendMessage(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID conversationId,
            @Valid @RequestBody SendMessageRequest request) {
        UUID currentUserId = principal.getUserId();
        return ApiResponse.success(
                conversationService.sendMessage(currentUserId, conversationId, request, List.of()));
    }

    @PostMapping(value = "/{conversationId}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "发送带图片的消息")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<MessageView> sendMessageWithImages(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID conversationId,
            @Valid @RequestPart("data") SendMessageRequest request,
            @RequestPart("files") @Size(min = 1, max = 9) List<MultipartFile> files) {
        return ApiResponse.success(conversationService.sendMessage(
                principal.getUserId(), conversationId, request, files));
    }

    @GetMapping("/{conversationId}/messages/{messageId}/images/{fileId}")
    @Operation(summary = "读取私聊图片")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ResponseEntity<Resource> readMessageImage(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID conversationId,
            @PathVariable UUID messageId,
            @PathVariable UUID fileId) {
        return conversationService.readImage(principal.getUserId(), conversationId, messageId, fileId).toResponse();
    }

    @PostMapping("/read-all")
    @Operation(summary = "标记全部会话已读")
    public ApiResponse<ReadAllConversationsView> markAllConversationsRead(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        UUID currentUserId = principal.getUserId();
        return ApiResponse.success(conversationService.markAllConversationsRead(currentUserId));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "查询私聊未读消息数")
    public ApiResponse<UnreadCountView> getUnreadSummary(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        UUID currentUserId = principal.getUserId();
        return ApiResponse.success(conversationService.getUnreadSummary(currentUserId));
    }

    @PostMapping("/{conversationId}/read")
    @Operation(summary = "标记指定会话已读")
    public ApiResponse<ConversationView> markConversationRead(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID conversationId) {
        UUID currentUserId = principal.getUserId();
        return ApiResponse.success(
                conversationService.markConversationRead(currentUserId, conversationId));
    }
}
