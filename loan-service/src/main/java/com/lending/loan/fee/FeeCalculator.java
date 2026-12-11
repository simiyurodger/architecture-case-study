package com.lending.loan.fee;

import com.lending.data.entity.ProductFeeEntity;
import com.lending.data.enums.DomainEnums.CalculationType;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class FeeCalculator {

    private FeeCalculator() {
    }

    public static BigDecimal calculate(ProductFeeEntity fee, BigDecimal baseAmount) {
        if (fee.getCalculationType() == CalculationType.FIXED) {
            return fee.getAmount();
        }

        BigDecimal percentage = fee.getAmount().divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
        return baseAmount.multiply(percentage).setScale(4, RoundingMode.HALF_UP);
    }
}
