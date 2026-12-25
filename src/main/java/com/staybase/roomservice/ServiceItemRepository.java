package com.staybase.roomservice;

import com.staybase.roomservice.ServiceItem.Category;
import com.staybase.shared.Names;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ServiceItemRepository {

    private final JdbcClient jdbc;

    ServiceItemRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<ServiceItem> all() {
        return jdbc.sql("SELECT * FROM service_item ORDER BY category, id")
                .query((row, index) -> new ServiceItem(
                        row.getLong("id"),
                        Category.valueOf(row.getString("category")),
                        new Names(row.getString("name_en"), row.getString("name_ar")),
                        new Names(row.getString("description_en"), row.getString("description_ar")),
                        row.getBigDecimal("price"),
                        row.getBoolean("active")))
                .list();
    }

    void add(ServiceItemForm form) {
        jdbc.sql("""
                        INSERT INTO service_item (category, name_en, name_ar, description_en, description_ar, price)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """)
                .params(
                        form.getCategory().name(),
                        form.getNameEn(),
                        form.getNameAr(),
                        form.getDetailsEn(),
                        form.getDetailsAr(),
                        form.getPrice())
                .update();
    }

    void update(Long id, ServiceItemForm form) {
        jdbc.sql("""
                        UPDATE service_item SET category = ?, name_en = ?, name_ar = ?, description_en = ?,
                            description_ar = ?, price = ?
                        WHERE id = ?
                        """)
                .params(
                        form.getCategory().name(),
                        form.getNameEn(),
                        form.getNameAr(),
                        form.getDetailsEn(),
                        form.getDetailsAr(),
                        form.getPrice(),
                        id)
                .update();
    }

    void setActive(Long id, boolean active) {
        jdbc.sql("UPDATE service_item SET active = ? WHERE id = ?")
                .params(active, id)
                .update();
    }
}
