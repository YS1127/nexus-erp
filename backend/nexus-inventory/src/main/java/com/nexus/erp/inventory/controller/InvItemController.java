package com.nexus.erp.inventory.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.inventory.dto.ItemSaveRequest;
import com.nexus.erp.inventory.entity.InvItem;
import com.nexus.erp.inventory.service.InvItemService;
import com.nexus.erp.system.audit.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory/items")
@RequiredArgsConstructor
public class InvItemController {

    private final InvItemService itemService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:item:view')")
    public R<PageResult<InvItem>> page(@Valid PageQuery query,
                                       @RequestParam(required = false) String itemType,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String status) {
        return R.ok(itemService.page(query, itemType, keyword, status));
    }

    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('inventory:item:view')")
    public R<List<InvItem>> options(@RequestParam(required = false) String itemType) {
        return R.ok(itemService.options(itemType));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:item:view')")
    public R<InvItem> detail(@PathVariable Long id) {
        return R.ok(itemService.getRequired(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('inventory:item:create')")
    @OperationLog(module = "inventory", action = "item:create")
    public R<Long> create(@Valid @RequestBody ItemSaveRequest request) {
        return R.ok(itemService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:item:update')")
    @OperationLog(module = "inventory", action = "item:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody ItemSaveRequest request) {
        itemService.update(id, request);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:item:delete')")
    @OperationLog(module = "inventory", action = "item:delete")
    public R<Void> delete(@PathVariable Long id) {
        itemService.delete(id);
        return R.ok();
    }
}
