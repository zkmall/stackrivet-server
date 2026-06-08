package com.stackrivet.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stackrivet.asset.entity.AssetEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AssetMapper extends BaseMapper<AssetEntity> {

    /**
     * Atomically flip a still-pending, owner-matched upload to {@code active}, recording the
     * real object size. Returns rows-affected: 1 = this caller won the completion, 0 = a
     * concurrent complete/abort already left the pending state (so the caller must not report
     * success over an aborted/finished row). The {@code status='pending' AND deleted=FALSE}
     * guard is what prevents "the row was soft-deleted by abort but complete still returns
     * active". The tenant interceptor still scopes the UPDATE to the current tenant; raw SQL
     * (not BaseMapper) so the status guard is part of the WHERE, not skipped by a prior read.
     */
    @Update("UPDATE sr_asset SET status = 'active', size_bytes = #{sizeBytes}, updated_at = #{now} "
            + "WHERE id = #{id} AND owner_id = #{ownerId} AND status = 'pending' AND deleted = FALSE")
    int activateIfPending(@Param("id") String id, @Param("ownerId") String ownerId,
                          @Param("sizeBytes") long sizeBytes, @Param("now") LocalDateTime now);

    /**
     * Atomically soft-delete a still-pending, owner-matched upload (the abort path). Returns
     * rows-affected: 1 = aborted, 0 = a concurrent complete already flipped it to active, so
     * the abort must NOT soft-delete a now-active asset. Mirrors the {@code @TableLogic}
     * soft-delete (sets {@code deleted}), but guarded on {@code status='pending'} so it is
     * race-safe; the tenant interceptor scopes it to the current tenant.
     */
    @Update("UPDATE sr_asset SET deleted = TRUE, deleted_at = #{now}, updated_at = #{now} "
            + "WHERE id = #{id} AND owner_id = #{ownerId} AND status = 'pending' AND deleted = FALSE")
    int softDeleteIfPending(@Param("id") String id, @Param("ownerId") String ownerId, @Param("now") LocalDateTime now);
}
