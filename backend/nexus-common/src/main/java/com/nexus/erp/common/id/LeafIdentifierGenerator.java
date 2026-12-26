package com.nexus.erp.common.id;

import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LeafIdentifierGenerator implements IdentifierGenerator {

    private final SegmentIdGenerator segmentIdGenerator;

    @Override
    public Number nextId(Object entity) {
        return segmentIdGenerator.nextId();
    }
}
