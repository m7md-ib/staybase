package com.staybase.roomservice;

import com.staybase.roomservice.ServiceItem.Category;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class ServiceItemForm {

    @NotNull(message = "{form.required}")
    private Category category;

    @NotBlank(message = "{form.required}")
    @Size(max = 80, message = "{form.long}")
    private String nameAr;

    @NotBlank(message = "{form.required}")
    @Size(max = 80, message = "{form.long}")
    private String nameEn;

    @NotNull(message = "{form.required}")
    @PositiveOrZero(message = "{service.price.negative}")
    @Digits(integer = 7, fraction = 3, message = "{room.price.digits}")
    private BigDecimal price;

    static ServiceItemForm of(ServiceItem item, int moneyDigits) {
        var form = new ServiceItemForm();
        form.category = item.category();
        form.nameAr = item.names().ar();
        form.nameEn = item.names().en();
        form.price = item.price().setScale(moneyDigits, RoundingMode.HALF_UP);
        return form;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getNameAr() {
        return nameAr;
    }

    public void setNameAr(String nameAr) {
        this.nameAr = nameAr == null ? null : nameAr.strip();
    }

    public String getNameEn() {
        return nameEn;
    }

    public void setNameEn(String nameEn) {
        this.nameEn = nameEn == null ? null : nameEn.strip();
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }
}
