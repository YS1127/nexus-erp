package com.nexus.erp.controller;

import com.nexus.erp.system.service.SysRoleService;
import com.nexus.erp.system.service.SysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @Autowired
    private SysUserService sysUserService;

    @GetMapping("/health")
    public String health() {
        return "Nexus ERP is running";
    }
}
