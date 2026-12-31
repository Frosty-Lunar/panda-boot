package com.panda.system.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SystemUserSavedViewMapper {
    record Row(String id, String name, boolean isDefault, int version, String snapshot) {}

    // Serialize writes for a user, including when there is no previous default to lock.
    @Select("SELECT id FROM system_users WHERE id = #{userId} FOR UPDATE")
    Long lockOwner(@Param("userId") long userId);

    @Select("""
            SELECT id, name, is_default AS isDefault, version, snapshot
            FROM system_user_saved_view WHERE user_id = #{userId} AND page_key = #{pageKey}
            ORDER BY is_default DESC, name, id
            """)
    List<Row> list(@Param("userId") long userId, @Param("pageKey") String pageKey);

    @Select("""
            SELECT version FROM system_user_saved_view
            WHERE user_id = #{userId} AND page_key = #{pageKey} AND id = #{id}
            FOR UPDATE
            """)
    Integer findVersion(@Param("userId") long userId, @Param("pageKey") String pageKey, @Param("id") String id);

    @Update("""
            UPDATE system_user_saved_view SET is_default = FALSE, version = version + 1
            WHERE user_id = #{userId} AND page_key = #{pageKey} AND is_default = TRUE AND id <> #{id}
            """)
    int clearOtherDefault(@Param("userId") long userId, @Param("pageKey") String pageKey, @Param("id") String id);

    @Insert("""
            INSERT INTO system_user_saved_view (user_id, page_key, id, name, is_default, version, snapshot)
            VALUES (#{userId}, #{pageKey}, #{row.id}, #{row.name}, #{row.isDefault}, #{row.version}, #{row.snapshot})
            """)
    int insert(@Param("userId") long userId, @Param("pageKey") String pageKey, @Param("row") Row row);

    @Update("""
            UPDATE system_user_saved_view SET name = #{row.name}, is_default = #{row.isDefault},
                version = #{row.version}, snapshot = #{row.snapshot}
            WHERE user_id = #{userId} AND page_key = #{pageKey} AND id = #{row.id} AND version = #{expectedVersion}
            """)
    int update(@Param("userId") long userId, @Param("pageKey") String pageKey, @Param("row") Row row,
               @Param("expectedVersion") int expectedVersion);

    @Delete("""
            DELETE FROM system_user_saved_view
            WHERE user_id = #{userId} AND page_key = #{pageKey} AND id = #{id} AND version = #{version}
            """)
    int delete(@Param("userId") long userId, @Param("pageKey") String pageKey, @Param("id") String id,
               @Param("version") int version);
}
