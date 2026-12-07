package com.fincarebackend.transfers.exchange;

import com.fincarebackend.accounts.Account;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "fincare.exchange-rates")
public class ExchangeRateProperties {

    private Map<Account.Currency, BigDecimal> rates = new EnumMap<>(Account.Currency.class);

    public Map<Account.Currency, BigDecimal> getRates() {
        return rates;
    }

    public void setRates(Map<Account.Currency, BigDecimal> rates) {
        this.rates = rates;
    }
}
