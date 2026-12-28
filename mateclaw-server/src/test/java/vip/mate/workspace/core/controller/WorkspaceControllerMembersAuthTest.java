package vip.mate.workspace.core.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import vip.mate.agent.AgentService;
import vip.mate.auth.model.UserEntity;
import vip.mate.auth.service.AuthService;
import vip.mate.workspace.core.service.WorkspaceService;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

class WorkspaceControllerMembersAuthTest {

    @Test
    void listMembersRequiresViewerPermissionForNonGlobalAdmin() throws Exception {
        WorkspaceService workspaceService = mock(WorkspaceService.class);
        AuthService authService = mock(AuthService.class);
        AgentService agentService = mock(AgentService.class);
        WorkspaceController controller = new WorkspaceController(workspaceService, authService, agentService);
        UserEntity user = new UserEntity();
        user.setId(42L);
        user.setUsername("alice");
        user.setRole("user");
        when(authService.findByUsername("alice")).thenReturn(user);
        when(workspaceService.listMembers(7L)).thenReturn(List.of());

        invokeListMembers(controller, 7L, new TestingAuthenticationToken("alice", "pw"));

        verify(workspaceService).requirePermission(7L, 42L, "viewer");
        verify(workspaceService).listMembers(7L);
    }

    @Test
    void listMembersLetsGlobalAdminBypassWorkspaceMembership() throws Exception {
        WorkspaceService workspaceService = mock(WorkspaceService.class);
        AuthService authService = mock(AuthService.class);
        AgentService agentService = mock(AgentService.class);
        WorkspaceController controller = new WorkspaceController(workspaceService, authService, agentService);
        UserEntity user = new UserEntity();
        user.setId(1L);
        user.setUsername("admin");
        user.setRole("admin");
        when(authService.findByUsername("admin")).thenReturn(user);
        when(workspaceService.listMembers(7L)).thenReturn(List.of());

        invokeListMembers(controller, 7L, new TestingAuthenticationToken("admin", "pw"));

        verify(workspaceService, never()).requirePermission(anyLong(), anyLong(), anyString());
        verify(workspaceService).listMembers(7L);
    }

    // 修改人:祝奔；时间：2026-12-28T02:09:56.029Z；修改原因/内容：适配 listMembers 新增的分页与模糊查询参数；代码来源：AI生成
    @Test
    void listMembersWithPaginationAndKeywordUsesPageQuery() throws Exception {
        WorkspaceService workspaceService = mock(WorkspaceService.class);
        AuthService authService = mock(AuthService.class);
        AgentService agentService = mock(AgentService.class);
        WorkspaceController controller = new WorkspaceController(workspaceService, authService, agentService);
        UserEntity user = new UserEntity();
        user.setId(42L);
        user.setUsername("alice");
        user.setRole("user");
        when(authService.findByUsername("alice")).thenReturn(user);
        when(authService.findUserIdsByKeyword("bob")).thenReturn(List.of(99L));
        when(workspaceService.pageMembers(7L, 1, 20, List.of(99L)))
                .thenReturn(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 20, 0));

        Method method = WorkspaceController.class.getMethod("listMembers", Long.class, Integer.class,
                Integer.class, String.class, Authentication.class);
        method.invoke(controller, 7L, 1, 20, "bob", new TestingAuthenticationToken("alice", "pw"));

        verify(workspaceService).requirePermission(7L, 42L, "viewer");
        verify(authService).findUserIdsByKeyword("bob");
        verify(workspaceService).pageMembers(7L, 1, 20, List.of(99L));
        verify(workspaceService, never()).listMembers(anyLong());
    }

    // 修改人:祝奔；时间：2026-12-28T02:09:56.029Z；修改原因/内容：适配 listMembers 新增的分页与模糊查询参数；代码来源：AI生成
    private void invokeListMembers(WorkspaceController controller, Long workspaceId,
                                   Authentication auth) throws Exception {
        Method method = WorkspaceController.class.getMethod("listMembers", Long.class, Integer.class,
                Integer.class, String.class, Authentication.class);
        assertNotNull(method);
        method.invoke(controller, workspaceId, null, null, null, auth);
    }
}
