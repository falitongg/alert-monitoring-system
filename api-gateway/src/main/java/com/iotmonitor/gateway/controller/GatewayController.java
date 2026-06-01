package com.iotmonitor.gateway.controller;

import com.iotmonitor.gateway.routing.RouteResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Set;

/** Single entry point: proxies every authenticated /api/** request to the target service by URL prefix. */
@RestController
public class GatewayController {

    /**
     * Headers never relayed in either direction: hop-by-hop headers (RFC 7230 section 6.1),
     * Content-Length/Transfer-Encoding (set per connection by RestClient), and the caller's
     * credentials (downstream services trust the gateway and do not re-authenticate).
     */
    private static final Set<String> SKIP_HEADERS = Set.of(
            HttpHeaders.HOST.toLowerCase(),
            HttpHeaders.CONTENT_LENGTH.toLowerCase(),
            HttpHeaders.TRANSFER_ENCODING.toLowerCase(),
            HttpHeaders.AUTHORIZATION.toLowerCase(),
            HttpHeaders.CONNECTION.toLowerCase(),
            "keep-alive",
            HttpHeaders.UPGRADE.toLowerCase(),
            HttpHeaders.TE.toLowerCase(),
            "trailer",
            HttpHeaders.PROXY_AUTHENTICATE.toLowerCase(),
            HttpHeaders.PROXY_AUTHORIZATION.toLowerCase());

    private final RouteResolver routeResolver;
    private final RestClient restClient;

    public GatewayController(
            RouteResolver routeResolver,
            @Value("${gateway.client.connect-timeout:2000}") int connectTimeoutMs,
            @Value("${gateway.client.read-timeout:5000}") int readTimeoutMs) {
        this.routeResolver = routeResolver;
        this.restClient = buildRestClient(connectTimeoutMs, readTimeoutMs);
    }

    /** RestClient with connect/read timeouts so a slow downstream cannot exhaust gateway threads (NFR-01). */
    private static RestClient buildRestClient(int connectTimeoutMs, int readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return RestClient.builder().requestFactory(factory).build();
    }

    /** Forwards the request to the resolved downstream service, relaying method, headers, body and status. */
    @RequestMapping("/api/**")
    public ResponseEntity<byte[]> proxy(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        String rawTarget = routeResolver.resolveBaseUrl(request.getRequestURI()) + request.getRequestURI()
                + (request.getQueryString() != null ? "?" + request.getQueryString() : "");
        // Pass a ready-made URI so RestClient does not re-encode the already-encoded path/query.
        URI target = URI.create(rawTarget);

        RestClient.RequestBodySpec spec = restClient
                .method(HttpMethod.valueOf(request.getMethod()))
                .uri(target)
                .headers(headers -> copyRequestHeaders(request, headers));
        if (body != null) {
            spec.body(body);
        }

        return spec.exchange((clientRequest, clientResponse) -> {
            byte[] responseBody = clientResponse.getBody() != null
                    ? StreamUtils.copyToByteArray(clientResponse.getBody())
                    : new byte[0];
            return ResponseEntity
                    .status(clientResponse.getStatusCode())
                    .headers(filterHeaders(clientResponse.getHeaders()))
                    .body(responseBody);
        });
    }

    /** Copies inbound headers except the skipped ones. */
    private void copyRequestHeaders(HttpServletRequest request, HttpHeaders headers) {
        Enumeration<String> names = request.getHeaderNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (!SKIP_HEADERS.contains(name.toLowerCase())) {
                headers.addAll(name, Collections.list(request.getHeaders(name)));
            }
        }
    }

    /** Drops the same skipped headers before re-serializing the downstream response. */
    private HttpHeaders filterHeaders(HttpHeaders source) {
        HttpHeaders out = new HttpHeaders();
        source.forEach((name, values) -> {
            if (!SKIP_HEADERS.contains(name.toLowerCase())) {
                out.addAll(name, values);
            }
        });
        return out;
    }
}
