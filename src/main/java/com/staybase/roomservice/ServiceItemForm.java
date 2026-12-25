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

    @Size(max = 500, message = "{form.long}")
    private String detailsAr;

    @Size(max = 500, message = "{form.long}")
    private String detailsEn;

    @NotNull(message = "{form.required}")
    @PositiveOrZero(message = "{service.price.negative}")
    @Digits(integer = 7, fraction = 3, message = "{room.price.digits}")
    private BigDecimal price;

    static ServiceItemForm of(ServiceItem item, int moneyDigits) {
        var form = new ServiceItemForm();
        form.category = item.category();
        form.nameAr = item.names().ar();
        form.nameEn = item.names().en();
        form.detailsAr = item.details().ar();
        form.detailsEn = item.details().en();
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

    public String getDetailsAr() {
        return detailsAr;
    }

    public void setDetailsAr(String detailsAr) {
        this.detailsAr = detailsAr == null || detailsAr.isBlank() ? null : detailsAr.strip();
    }

    public String getDetailsEn() {
        return detailsEn;
    }

    public void setDetailsEn(String detailsEn) {
        this.detailsEn = detailsEn == null || detailsEn.isBlank() ? null : detailsEn.strip();
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }
}
