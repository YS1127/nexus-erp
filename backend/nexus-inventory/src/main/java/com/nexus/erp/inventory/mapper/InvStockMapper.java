package com.nexus.erp.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nexus.erp.inventory.entity.InvStock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface InvStockMapper extends BaseMapper<InvStock> {

    @Update("""
            UPDATE inv_stock
            SET total_qty = total_qty + #{qty},
                available_qty = available_qty + #{qty},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE item_id = #{itemId} AND deleted = 0
            """)
    int increaseAvailable(@Param("itemId") Long itemId, @Param("qty") BigDecimal qty);

    @Update("""
            UPDATE inv_stock
            SET total_qty = total_qty - #{qty},
                available_qty = available_qty - #{qty},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE item_id = #{itemId} AND deleted = 0 AND available_qty >= #{qty}
            """)
    int decreaseAvailable(@Param("itemId") Long itemId, @Param("qty") BigDecimal qty);

    @Update("""
            UPDATE inv_stock
            SET available_qty = available_qty - #{qty},
                locked_qty = locked_qty + #{qty},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE item_id = #{itemId} AND deleted = 0 AND available_qty >= #{qty}
            """)
    int lockAvailable(@Param("itemId") Long itemId, @Param("qty") BigDecimal qty);

    @Update("""
            UPDATE inv_stock
            SET available_qty = available_qty + #{qty},
                locked_qty = locked_qty - #{qty},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE item_id = #{itemId} AND deleted = 0 AND locked_qty >= #{qty}
            """)
    int unlockLocked(@Param("itemId") Long itemId, @Param("qty") BigDecimal qty);

    @Update("""
            UPDATE inv_stock
            SET total_qty = total_qty - #{qty},
                locked_qty = locked_qty - #{qty},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE item_id = #{itemId} AND deleted = 0 AND locked_qty >= #{qty}
            """)
    int deductLocked(@Param("itemId") Long itemId, @Param("qty") BigDecimal qty);
}
