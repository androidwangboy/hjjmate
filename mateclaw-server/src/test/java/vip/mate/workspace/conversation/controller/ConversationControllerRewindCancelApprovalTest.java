package vip.mate.workspace.conversation.controller;

// 修改人:祝奔；时间：2026-12-25T10:22:02.684Z；修改原因/内容：验证会话回退时按 conversation_id 取消未审批的 Dify 待审批记录；代码来源：AI生成

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import vip.mate.channel.web.ChatStreamTracker;
import vip.mate.common.result.R;
import vip.mate.team.service.TeamWorkerConversationGovernanceService;
import vip.mate.workflow.dify.service.DifyApprovalService;
import vip.mate.workspace.conversation.ConversationService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationControllerRewindCancelApprovalTest {

    @Mock private ConversationService conversationService;
    @Mock private ChatStreamTracker streamTracker;
    @Mock private TeamWorkerConversationGovernanceService teamWorkerGovernanceService;
    @Mock private DifyApprovalService difyApprovalService;
    @Mock private Authentication authentication;

    private ConversationController controller;

    @BeforeEach
    void setUp() {
        controller = new ConversationController(conversationService, streamTracker,
                teamWorkerGovernanceService, difyApprovalService);
        when(authentication.getName()).thenReturn("alice");
    }

    @Test
    void rewind_cancelsPendingDifyApprovals_forConversation() {
        String conversationId = "conv-1";
        Long messageId = 42L;
        ConversationService.RewindResult result = new ConversationService.RewindResult(2, 5, "preview");
        when(conversationService.isConversationOwner(conversationId, "alice")).thenReturn(true);
        when(streamTracker.isRunning(conversationId)).thenReturn(false);
        when(conversationService.rewindToMessage(conversationId, messageId)).thenReturn(result);

        R<ConversationService.RewindResult> response =
                controller.rewindToMessage(conversationId, messageId, authentication);

        assertEquals(200, response.getCode());
        verify(difyApprovalService).cancelPendingByConversation(conversationId);
    }

    @Test
    void rewind_doesNotCancelApprovals_whenMessageNotFound() {
        String conversationId = "conv-1";
        Long messageId = 42L;
        when(conversationService.isConversationOwner(conversationId, "alice")).thenReturn(true);
        when(streamTracker.isRunning(conversationId)).thenReturn(false);
        when(conversationService.rewindToMessage(conversationId, messageId)).thenReturn(null);

        R<ConversationService.RewindResult> response =
                controller.rewindToMessage(conversationId, messageId, authentication);

        assertEquals(404, response.getCode());
        verify(difyApprovalService, never()).cancelPendingByConversation(conversationId);
    }

    @Test
    void rewind_doesNotCancelApprovals_whenStreamRunning() {
        String conversationId = "conv-1";
        Long messageId = 42L;
        when(conversationService.isConversationOwner(conversationId, "alice")).thenReturn(true);
        when(streamTracker.isRunning(conversationId)).thenReturn(true);

        R<ConversationService.RewindResult> response =
                controller.rewindToMessage(conversationId, messageId, authentication);

        assertEquals(409, response.getCode());
        verify(difyApprovalService, never()).cancelPendingByConversation(conversationId);
    }
}
