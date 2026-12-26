package com.nexus.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SystemMasterIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAsAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantCode": "DEMO",
                                  "username": "admin",
                                  "password": "Admin@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }

    @Test
    void factoryMasterDataLifecycleAndReferentialChecksShouldWork() throws Exception {
        String token = loginAsAdmin();

        // 1. Create Workshop
        MvcResult wsRes = mockMvc.perform(post("/api/v1/system/workshops")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workshopCode": "WS-01",
                                  "workshopName": "一号总装车间"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        long workshopId = objectMapper.readTree(wsRes.getResponse().getContentAsString()).path("data").asLong();

        // 2. Create Production Line under Workshop
        MvcResult lineRes = mockMvc.perform(post("/api/v1/system/production-lines")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workshopId": %d,
                                  "lineCode": "LINE-A",
                                  "lineName": "A 装配产线"
                                }
                                """.formatted(workshopId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        long lineId = objectMapper.readTree(lineRes.getResponse().getContentAsString()).path("data").asLong();

        // 3. Cannot delete workshop while it has lines
        mockMvc.perform(delete("/api/v1/system/workshops/" + workshopId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900));

        // 4. Create Equipment under Line
        MvcResult eqRes = mockMvc.perform(post("/api/v1/system/equipments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workshopId": %d,
                                  "lineId": %d,
                                  "deviceCode": "EQ-CNC-01",
                                  "deviceName": "数控加工中心 01",
                                  "deviceType": "CNC",
                                  "model": "VMC-850"
                                }
                                """.formatted(workshopId, lineId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        long eqId = objectMapper.readTree(eqRes.getResponse().getContentAsString()).path("data").asLong();

        // 5. Update Equipment status via PATCH
        mockMvc.perform(patch("/api/v1/system/equipments/" + eqId + "/status")
                        .param("status", "RUNNING")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        // 6. Query equipments by workshop & status
        mockMvc.perform(get("/api/v1/system/equipments")
                        .param("workshopId", String.valueOf(workshopId))
                        .param("status", "RUNNING")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].deviceCode").value("EQ-CNC-01"));

        // 7. Create & list Tenant
        mockMvc.perform(post("/api/v1/system/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantCode": "ACME",
                                  "tenantName": "ACME 制造"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/system/tenants")
                        .param("keyword", "ACME")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
    }
}
