package com.fincarebackend.transfers.exchange;

import com.fincarebackend.BadRequestException;
import com.fincarebackend.accounts.Account;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class ExchangeRateService {

    public record ConversionResult(BigDecimal exchangeRate, BigDecimal destinationAmount) {}

    private final ExchangeRateProperties properties;

    public ExchangeRateService(ExchangeRateProperties properties) {
        this.properties = properties;
    }

    public BigDecimal getRate(Account.Currency from, Account.Currency to) throws BadRequestException {
        if (from == to) {
            return BigDecimal.ONE.setScale(4, RoundingMode.HALF_UP);
        }

        BigDecimal fromRate = properties.getRates().get(from);
        BigDecimal toRate = properties.getRates().get(to);

        if (fromRate == null || toRate == null || fromRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Unsupported currency conversion: " + from + " to " + to);
        }

        return toRate.divide(fromRate, 6, RoundingMode.HALF_UP);
    }

    public ConversionResult convert(BigDecimal sourceAmount, Account.Currency from, Account.Currency to) throws BadRequestException {
        BigDecimal normalizedSourceAmount = sourceAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal rate = getRate(from, to);

        if (from == to) {
            return new ConversionResult(rate, normalizedSourceAmount);
        }

        BigDecimal destinationAmount = normalizedSourceAmount
                .multiply(rate)
                .setScale(2, RoundingMode.HALF_UP);

        if (destinationAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Transfer amount is too small after currency conversion");
        }

        return new ConversionResult(rate, destinationAmount);
    }
}
