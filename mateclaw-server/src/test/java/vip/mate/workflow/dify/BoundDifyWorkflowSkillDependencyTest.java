package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-25T02:45:00.000Z；修改原因/内容：诊断/回归测试：技能引用 run_bound_dify_workflow 时的依赖扫描；代码来源：AI生成

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import vip.mate.MateClawApplication;
import vip.mate.skill.runtime.SkillDependencyChecker;
import vip.mate.skill.runtime.SkillFrontmatterParser;
import vip.mate.tool.ToolRegistry;
import vip.mate.workflow.dify.service.BoundDifyWorkflowTool;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证技能依赖扫描能否识别动态注入的绑定工作流工具。 */
@SpringBootTest(
        classes = MateClawApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:dify_bound_skill_diag_${random.uuid};MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.ai.dashscope.api-key=test-key",
        "spring.main.web-application-type=none"
})
class BoundDifyWorkflowSkillDependencyTest {

    @Autowired private ToolRegistry toolRegistry;
    @Autowired private SkillDependencyChecker dependencyChecker;
    @Autowired private SkillFrontmatterParser frontmatterParser;

    @Test
    void skillCanReferenceBoundWorkflowTool() {
        var names = toolRegistry.availableFunctionNames();
        assertTrue(names.contains(BoundDifyWorkflowTool.TOOL_NAME),
                "availableFunctionNames 应包含动态工具 " + BoundDifyWorkflowTool.TOOL_NAME + "，实际=" + names.stream().filter(n -> n.contains("dify")).toList());

        String md = "---\nname: demo\ndependencies:\n  tools:\n    - " + BoundDifyWorkflowTool.TOOL_NAME + "\n---\nbody\n";
        var deps = frontmatterParser.parse(md).getDependencies();
        var result = dependencyChecker.check(deps, List.of(), "demo");
        assertTrue(result.isSatisfied(), "技能引用绑定工作流工具应通过依赖检查: " + result.getSummary());
    }
}
