package com.nexus.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.system.entity.SysDept;
import com.nexus.erp.system.mapper.SysDeptMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M1IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SegmentIdGenerator segmentIdGenerator;

    @Autowired
    private SysDeptMapper deptMapper;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void leafSegmentJdbcAllocatorShouldProduceMonotonicIds() {
        long id1 = segmentIdGenerator.nextId();
        long id2 = segmentIdGenerator.nextId();
        assertThat(id1).isGreaterThan(1_000_000L);
        assertThat(id2).isEqualTo(id1 + 1);
    }

    @Test
    void multiTenantIsolationShouldPreventCrossTenantReads() {
        TenantContext.setTenantId(2001L);
        SysDept d1 = new SysDept();
        d1.setParentId(0L);
        d1.setAncestors("0");
        d1.setDeptName("Tenant 2001 HQ");
        d1.setSortOrder(1);
        d1.setStatus("ACTIVE");
        deptMapper.insert(d1);

        TenantContext.setTenantId(2002L);
        SysDept d2 = new SysDept();
        d2.setParentId(0L);
        d2.setAncestors("0");
        d2.setDeptName("Tenant 2002 HQ");
        d2.setSortOrder(1);
        d2.setStatus("ACTIVE");
        deptMapper.insert(d2);

        TenantContext.setTenantId(2001L);
        List<SysDept> t1Depts = deptMapper.selectList(null);
        assertThat(t1Depts).extracting(SysDept::getDeptName)
                .contains("Tenant 2001 HQ")
                .doesNotContain("Tenant 2002 HQ");

        TenantContext.setTenantId(2002L);
        List<SysDept> t2Depts = deptMapper.selectList(null);
        assertThat(t2Depts).extracting(SysDept::getDeptName)
                .contains("Tenant 2002 HQ")
                .doesNotContain("Tenant 2001 HQ");
    }

    @Test
    void loginAndProtectedEndpointShouldWorkWithJwt() throws Exception {
        String loginBody = """
                {
                  "tenantCode": "DEMO",
                  "username": "admin",
                  "password": "Admin@123"
                }
                """;

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("admin"))
                .andReturn();

        JsonNode root = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = root.path("data").path("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.tenantId").value(1001))
                .andExpect(jsonPath("$.data.username").value("admin"));

        mockMvc.perform(get("/api/v1/system/depts/tree")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].deptName").value("总经办"));
    }
}
