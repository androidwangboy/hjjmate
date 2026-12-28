package vip.mate.workspace.core.controller;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vip.mate.agent.AgentService;
import vip.mate.agent.model.AgentEntity;
import vip.mate.auth.model.UserEntity;
import vip.mate.auth.model.UserPrimissionEntity;
import vip.mate.auth.service.AuthService;
import vip.mate.common.result.R;
import vip.mate.exception.MateClawException;
import vip.mate.workspace.core.annotation.RequireGlobalAdmin;
import vip.mate.workspace.core.model.WorkspaceAccessVO;
import vip.mate.workspace.core.model.WorkspaceEntity;
import vip.mate.workspace.core.model.WorkspaceMemberEntity;
import vip.mate.workspace.core.model.WorkspaceWithRoleVO;
import vip.mate.workspace.core.service.WorkspaceService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 工作区管理接口
 *
 * @author MateClaw Team
 */
@Tag(name = "工作区管理")
@RestController
@RequestMapping("/api/v1/workspaces")
@RequiredArgsConstructor
public class WorkspaceController {

    private final WorkspaceService workspaceService;
    private final AuthService authService;
    private final AgentService agentService;

    // ==================== 工作区 CRUD ====================

    @Operation(summary = "获取当前用户的工作区列表（含 memberRole 与 effectiveRole）")
    @GetMapping
    public R<List<WorkspaceWithRoleVO>> list(Authentication auth) {
        UserEntity user = resolveUser(auth);
        boolean isGlobalAdmin = isGlobalAdmin(user);
        return R.ok(workspaceService.listWithRoleByUserId(user.getId(), isGlobalAdmin));
    }

    @Operation(summary = "获取工作区详情")
    @GetMapping("/{id}")
    public R<WorkspaceEntity> get(@PathVariable Long id) {
        return R.ok(workspaceService.getById(id));
    }

    @Operation(summary = "获取当前用户在指定工作区的访问能力（路由守卫消费）")
    @GetMapping("/{id}/access")
    public R<WorkspaceAccessVO> getAccess(@PathVariable Long id, Authentication auth) {
        UserEntity user = resolveUser(auth);
        boolean isGlobalAdmin = isGlobalAdmin(user);
        return R.ok(workspaceService.getAccess(id, user.getId(), isGlobalAdmin));
    }

    @Operation(summary = "创建工作区")
    @PostMapping
    @RequireGlobalAdmin
    public R<WorkspaceEntity> create(@RequestBody WorkspaceEntity entity, Authentication auth) {
        Long userId = resolveUserId(auth);
        return R.ok(workspaceService.create(entity, userId));
    }

    @Operation(summary = "更新工作区")
    @PutMapping("/{id}")
    public R<WorkspaceEntity> update(@PathVariable Long id, @RequestBody WorkspaceEntity entity, Authentication auth) {
        Long userId = resolveUserId(auth);
        workspaceService.requirePermission(id, userId, "admin");
        entity.setId(id);
        return R.ok(workspaceService.update(entity));
    }

    @Operation(summary = "删除工作区")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id, Authentication auth) {
        Long userId = resolveUserId(auth);
        workspaceService.requirePermission(id, userId, "owner");
        workspaceService.delete(id);
        return R.ok();
    }

    // ==================== 成员管理 ====================

    // 修改人:祝奔；时间：2026-12-28T02:09:56.029Z；修改原因/内容：listMembers 支持分页（每页默认 20 条）及按用户名/昵称模糊查询；未传分页参数时保持原列表行为以兼容既有调用方；代码来源：AI生成
    @Operation(summary = "获取工作区成员列表（支持分页及用户名/昵称模糊查询）")
    @GetMapping("/{id}/members")
    public R<?> listMembers(@PathVariable Long id,
                            @RequestParam(required = false) Integer page,
                            @RequestParam(required = false) Integer size,
                            @RequestParam(required = false) String keyword,
                            Authentication auth) {
        UserEntity currentUser = resolveUser(auth);
        if (!isGlobalAdmin(currentUser)) {
            workspaceService.requirePermission(id, currentUser.getId(), "viewer");
        }
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        // 未传分页/查询参数时保持原有全量列表行为（兼容内部调用方）
        if (page == null && size == null && !hasKeyword) {
            return R.ok(enrichMembers(id, workspaceService.listMembers(id), auth));
        }
        int boundedPage = Math.max(page == null ? 1 : page, 1);
        int boundedSize = Math.min(Math.max(size == null ? 20 : size, 1), 200);
        List<Long> matchedUserIds = hasKeyword ? authService.findUserIdsByKeyword(keyword) : null;
        IPage<WorkspaceMemberEntity> memberPage = workspaceService.pageMembers(id, boundedPage, boundedSize, matchedUserIds);
        enrichMembers(id, memberPage.getRecords(), auth);
        return R.ok(memberPage);
    }

    // 修改人:祝奔；时间：2026-12-28T02:09:56.029Z；修改原因/内容：抽取成员信息回填逻辑，改为批量查询用户并按需缓存工作区专家列表，避免 N+1 查询；代码来源：AI生成
    private List<WorkspaceMemberEntity> enrichMembers(Long workspaceId, List<WorkspaceMemberEntity> members, Authentication auth) {
        if (members == null || members.isEmpty()) {
            return members;
        }
        List<Long> userIds = members.stream()
                .map(WorkspaceMemberEntity::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, UserEntity> userMap = authService.findUsersByIds(userIds);
        List<AgentEntity> workspaceAgents = null;
        for (WorkspaceMemberEntity m : members) {
            if (m.getUserId() == null) {
                continue;
            }
            UserEntity user = userMap.get(m.getUserId());
            if (user != null) {
                m.setUsername(user.getUsername());
                m.setNickname(user.getNickname());

                List<UserPrimissionEntity> userPrimissionEntities = authService.findPermission(m.getUserId());
                if (CollUtil.isNotEmpty(userPrimissionEntities)) {
                    List<Long> agentIds = userPrimissionEntities.stream()
                            .filter(s -> s != null && s.getAgentId() != null)
                            .map(UserPrimissionEntity::getAgentId)
                            .distinct()
                            .toList();
                    if (workspaceAgents == null) {
                        workspaceAgents = agentService.listAgentsByWorkspace(workspaceId, true, auth);
                    }
                    List<AgentEntity> agentEntities = CollUtil.isEmpty(workspaceAgents) ? List.of()
                            : workspaceAgents.stream()
                                    .filter(s -> s != null && agentIds.contains(s.getId()))
                                    .toList();
                    m.setAgents(agentEntities);
                }
            }
        }
        return members;
    }

    @Operation(summary = "添加工作区成员")
    @PostMapping("/{id}/members")
    public R<WorkspaceMemberEntity> addMember(@PathVariable Long id,
                                               @RequestBody Map<String, Object> body,
                                               Authentication auth) {
        Long userId = resolveUserId(auth);
        workspaceService.requirePermission(id, userId, "admin");

        Long targetUserId;
        if (body.containsKey("username")) {
            String username = body.get("username").toString().trim();
            String password = body.containsKey("password") && body.get("password") != null
                    ? body.get("password").toString().trim() : null;
            UserEntity target = authService.findByUsername(username);
            if (target == null) {
                // User does not exist — create account (password required)
                if (password == null || password.isBlank()) {
                    throw new MateClawException("err.workspace.user_not_found",
                            "User not found: " + username + ". Provide a password to create the account.");
                }
                UserEntity newUser = new UserEntity();
                newUser.setUsername(username);
                newUser.setPassword(password);
                newUser.setNickname(body.containsKey("nickname")
                        ? body.get("nickname").toString() : username);
                target = authService.createUser(newUser);
            }
            // Existing users are added as-is. A workspace admin must NOT be able
            // to reset another account's password (including a global admin's)
            // through the member-add path — that would be an account-takeover
            // vector. Password changes go through the dedicated reset flow.
            targetUserId = target.getId();
        } else {
            targetUserId = Long.valueOf(body.get("userId").toString());
        }
        //更新用户所能使用专家权限
        if (body.containsKey("agents")){
            List<String> agentList = (ArrayList<String>)body.get("agents");
            authService.updatePrimission(targetUserId, agentList);
        }

        String role = body.containsKey("role") ? body.get("role").toString() : "member";
        return R.ok(workspaceService.addMember(id, targetUserId, role));
    }

    @Operation(summary = "更新成员角色")
    @PutMapping("/{id}/members/{targetUserId}")
    public R<WorkspaceMemberEntity> updateMemberRole(@PathVariable Long id,
                                                      @PathVariable Long targetUserId,
                                                      @RequestBody Map<String, Object> body,
                                                      Authentication auth) {
        Long userId = resolveUserId(auth);
        workspaceService.requirePermission(id, userId, "admin");
        //更新用户所能使用专家权限
        if (body.containsKey("agents")){
            List<String> agentList = (ArrayList<String>)body.get("agents");
            authService.updatePrimission(targetUserId, agentList);
        }
        // Path variable is the member's USER id (not the membership row id):
        // WorkspaceService resolves membership by (workspaceId, userId).
        return R.ok(workspaceService.updateMemberRole(id, targetUserId, (String)body.get("role")));
    }

    @Operation(summary = "移除工作区成员")
    @DeleteMapping("/{id}/members/{targetUserId}")
    public R<Void> removeMember(@PathVariable Long id, @PathVariable Long targetUserId, Authentication auth) {
        Long userId = resolveUserId(auth);
        workspaceService.requirePermission(id, userId, "admin");
        // Path variable is the member's USER id (not the membership row id):
        // WorkspaceService resolves membership by (workspaceId, userId).
        workspaceService.removeMember(id, targetUserId);
        return R.ok();
    }

    // ==================== 工具方法 ====================

    private Long resolveUserId(Authentication auth) {
        return resolveUser(auth).getId();
    }

    private UserEntity resolveUser(Authentication auth) {
        String username = auth.getName();
        UserEntity user = authService.findByUsername(username);
        if (user == null) {
            throw new MateClawException("用户不存在: " + username);
        }
        return user;
    }

    private boolean isGlobalAdmin(UserEntity user) {
        return user != null && "admin".equalsIgnoreCase(user.getRole());
    }
}
