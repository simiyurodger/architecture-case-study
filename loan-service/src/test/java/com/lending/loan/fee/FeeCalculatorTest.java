package com.lending.loan.fee;

import com.lending.data.entity.ProductFeeEntity;
import com.lending.data.enums.DomainEnums.CalculationType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class FeeCalculatorTest {

    @Test
    void calculatesFixedFee() {
        ProductFeeEntity fee = ProductFeeEntity.builder()
                .calculationType(CalculationType.FIXED)
                .amount(new BigDecimal("500.0000"))
                .build();

        assertThat(FeeCalculator.calculate(fee, new BigDecimal("40000.0000")))
                .isEqualByComparingTo(new BigDecimal("500.0000"));
    }

    @Test
    void calculatesPercentageFee() {
        ProductFeeEntity fee = ProductFeeEntity.builder()
                .calculationType(CalculationType.PERCENTAGE)
                .amount(new BigDecimal("5.0000"))
                .build();

        assertThat(FeeCalculator.calculate(fee, new BigDecimal("40000.0000")))
                .isEqualByComparingTo(new BigDecimal("2000.0000"));
    }
}
