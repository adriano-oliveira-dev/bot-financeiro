package com.financeiro;

import com.financeiro.expense.ExpenseServiceApplication;
import com.financeiro.expense.exception.ApiExceptionHandler;
import com.financeiro.whatsapp.WhatsAppServiceApplication;
import com.financeiro.whatsapp.client.ExpenseServiceClient;
import com.financeiro.whatsapp.client.HttpExpenseManagementGateway;
import com.financeiro.whatsapp.config.ExpenseClientConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

@SpringBootApplication
@ComponentScan(excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
                ExpenseServiceApplication.class,
                WhatsAppServiceApplication.class,
                com.financeiro.expense.config.TimeConfiguration.class,
                ApiExceptionHandler.class,
                ExpenseServiceClient.class,
                HttpExpenseManagementGateway.class,
                ExpenseClientConfiguration.class
        }),
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.financeiro\\.expense\\.expense\\.api\\..*")
})
public class PilotApplication {
    public static void main(String[] args) {
        SpringApplication.run(PilotApplication.class, args);
    }
}
