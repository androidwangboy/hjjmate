package vip.mate.approval;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vip.mate.common.result.R;
import vip.mate.workspace.conversation.ConversationService;

import java.util.List;
import java.util.Map;

/**
 * Approval read-only endpoints.
 * <p>
 * Web approve / deny actions ride the SSE {@code POST /chat/stream} path with
 * {@code /approve} or {@code /deny} text commands ({@link vip.mate.channel.web.ChatController}
 * intercepts), so a write-style {@code POST /approve} REST endpoint was deleted
 * in RFC-067 PR 6 — it bypassed the unified workflow lifecycle and let any
 * future caller silently regress to the pre-RFC ghost-approval state.
 * <p>
 * Only {@link #getPendingApprovals} remains, used by the frontend for hydration
 * after page refresh.
 *
 * @author MateClaw Team
 */
@Tag(name = "工具审批")
@Slf4j
@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalWorkflowService approvalService;
    private final ConversationService conversationService;

    // 修改人:祝奔；时间：2026-12-25T08:00:41.297Z；修改原因/内容：合并 Dify 收件箱待审批到 hydration 端点；字段注入以保持原构造器兼容；代码来源：AI生成
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private vip.mate.workflow.dify.service.DifyApprovalService difyApprovalService;

    /**
     * Hydration query for page refresh: returns every pending approval still
     * waiting in the conversation. The frontend uses this to rebuild the
     * approval banner after a reload.
     */
    @Operation(summary = "查询待审批记录")
    @GetMapping("/{conversationId}/pending-approvals")
    public R<List<Map<String, Object>>> getPendingApprovals(
            @PathVariable String conversationId,
            @RequestHeader(value = "X-Workspace-Id", required = false) Long workspaceId,
            Authentication auth) {

        if (auth == null) {
            return R.fail(401, "未登录，请先登录");
        }
        String username = auth.getName();

        if (!conversationService.isConversationOwner(conversationId, username)) {
            return R.fail(403, "无权访问该会话");
        }

        List<Map<String, Object>> pending = new java.util.ArrayList<>(
                approvalService.getPendingByConversation(conversationId));
        // 修改人:祝奔；时间：2026-12-25T08:00:41.297Z；修改原因/内容：并入 Dify 收件箱中该会话的待审批，使前端 hydration 的 serverIds 包含 dify: 单号，避免反向对齐误判 expired；代码来源：AI生成
        if (difyApprovalService != null) {
            pending.addAll(difyApprovalService.listPendingByConversation(
                    workspaceId != null ? workspaceId : 1L, username, conversationId));
        }
        return R.ok(pending);
    }
}
