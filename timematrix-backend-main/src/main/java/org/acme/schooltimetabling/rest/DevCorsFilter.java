package org.acme.schooltimetabling.rest;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

@Provider
@PreMatching
@Priority(Priorities.HEADER_DECORATOR)
public class DevCorsFilter implements ContainerRequestFilter, ContainerResponseFilter {

    // Allowed UI origins for local dev
    private static final String ALLOWED_ORIGINS = "http://localhost:5173,http://localhost:3000";

    @Override
    public void filter(ContainerRequestContext requestContext) {
        String origin = requestContext.getHeaderString("Origin");
        boolean isPreflight = "OPTIONS".equalsIgnoreCase(requestContext.getMethod());
        if (origin != null && isAllowedOrigin(origin) && isPreflight) {
            Response.ResponseBuilder rb = Response.ok();
            addCors(rb, origin);
            // Preflight extras
            rb.header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            rb.header("Access-Control-Allow-Headers", "Authorization, Content-Type, Accept, X-Requested-With");
            rb.header("Access-Control-Max-Age", "86400");
            requestContext.abortWith(rb.build()); // short-circuit preflight
        }
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
        String origin = requestContext.getHeaderString("Origin");
        if (origin != null && isAllowedOrigin(origin)) {
            addCorsHeaders(responseContext.getHeaders(), origin);
        }
    }

    private boolean isAllowedOrigin(String origin) {
    if (origin == null) return false;
    String o = origin.toLowerCase();
    // Allow common local dev origins
    return o.startsWith("http://localhost:")
        || o.startsWith("http://127.0.0.1:")
        || o.startsWith("http://[::1]:");
}

    // For normal responses (headers map)
    private void addCorsHeaders(MultivaluedMap<String, Object> headers, String origin) {
        headers.putSingle("Access-Control-Allow-Origin", origin);
        headers.putSingle("Access-Control-Allow-Credentials", "true");
        headers.putSingle("Vary", "Origin");
        headers.putSingle("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        headers.putSingle("Access-Control-Allow-Headers", "Authorization, Content-Type, Accept, X-Requested-With");
    }

    // For preflight builder
    private void addCors(Response.ResponseBuilder rb, String origin) {
        rb.header("Access-Control-Allow-Origin", origin);
        rb.header("Access-Control-Allow-Credentials", "true");
        rb.header("Vary", "Origin");
    }
}