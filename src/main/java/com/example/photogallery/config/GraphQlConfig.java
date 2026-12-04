package com.example.photogallery.config;

import graphql.scalars.ExtendedScalars;
import graphql.schema.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

@Configuration
public class GraphQlConfig {

    @Bean
    public RuntimeWiringConfigurer runtimeWiringConfigurer() {
        // Кастомный универсальный скаляр DateTime, который умеет сериализовать и LocalDateTime, и OffsetDateTime
        GraphQLScalarType dateTimeScalar = GraphQLScalarType.newScalar()
                .name("DateTime")
                .description("Универсальный ISO-8601 DateTime скаляр")
                .coercing(new Coercing<Object, String>() {
                    @Override
                    public String serialize(Object dataFetcherResult) {
                        if (dataFetcherResult instanceof LocalDateTime ldt) {
                            return ldt.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                        } else if (dataFetcherResult instanceof OffsetDateTime odt) {
                            return odt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                        } else if (dataFetcherResult instanceof String str) {
                            return str;
                        }
                        throw new CoercingSerializeException("Невозможно преобразовать в дату: " + dataFetcherResult);
                    }

                    @Override
                    public Object parseValue(Object input) {
                        if (input instanceof String str) {
                            return OffsetDateTime.parse(str);
                        }
                        throw new CoercingParseValueException("Ожидалась строка с датой: " + input);
                    }

                    @Override
                    public Object parseLiteral(Object input) {
                        if (input instanceof graphql.language.StringValue strVal) {
                            return OffsetDateTime.parse(strVal.getValue());
                        }
                        throw new CoercingParseLiteralException("Ожидался литерал строки: " + input);
                    }
                })
                .build();

        return wiringBuilder -> wiringBuilder.scalar(dateTimeScalar);
    }
}