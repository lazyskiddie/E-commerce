package com.ecom.AgentService.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.DefaultUriBuilderFactory;

import java.time.Duration;

@Configuration
public class CatalogClientConfig {

    @Bean
    public RestClient catalogRestClient(@Value("${services.product.url}") String baseUrl) {
        // timeouts: a slow ProductService must not keep an LLM request (and its tool loop) hanging
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));

        // VALUES_ONLY: the model controls the search keyword, so every URI variable value is strictly encoded
        // (a keyword like "a&size=999" stays one value and cannot add or change query parameters).
        DefaultUriBuilderFactory uriFactory = new DefaultUriBuilderFactory(baseUrl);
        uriFactory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.VALUES_ONLY);

        return RestClient.builder().uriBuilderFactory(uriFactory).requestFactory(factory).build();
    }
}
