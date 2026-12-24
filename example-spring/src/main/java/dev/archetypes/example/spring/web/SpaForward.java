package dev.archetypes.example.spring.web;

import java.io.IOException;
import java.time.Duration;
import java.util.regex.Pattern;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * The back office routes on the client (Phase 14): {@code /orders/123} has no file behind it, so it is answered with the
 * app's {@code index.html}, which shows the right screen. Files under {@code static/} are served as they are; a path
 * the server owns ({@code /api}, and {@code /h2-console} when the console is off), or one whose last segment has a dot
 * (a file name), is left to 404 as before, so the API keeps its problem-details 404s and a missing script is not
 * answered with a page.
 *
 * <p>A resource handler rather than a forwarding controller: a {@code @GetMapping} pattern cannot say "the last segment
 * has no dot" after a {@code /**} (the path-pattern parser allows {@code /**} only at the end), and without that test
 * the app's own {@code /assets/*.js} would be answered with the page.
 */
@Configuration
class SpaForward implements WebMvcConfigurer {

    private static final String APP = "index.html";

    /** Paths that are never the app's: under a prefix the server owns, or naming a file (a dot in the last segment). */
    private static final Pattern NOT_THE_APP = Pattern.compile("^(?:api|h2-console)(?:/.*)?$|\\.[^/]*$");

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Vite names these files by their content hash, so they never change under the same name. Registered first so
        // it wins over /**; a missing one is a plain 404, not the page.
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/static/assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                // The page names the hashed assets, so it must be fetched fresh. Jib stamps files with 1970, which
                // would otherwise make Last-Modified let browsers keep a stale page and answer 304 for years.
                .setCacheControl(CacheControl.noCache())
                .setUseLastModified(false)
                // No cache: it is keyed by request path, and every client route resolves, so each distinct path
                // would add an entry that is never evicted.
                .resourceChain(false)
                .addResolver(new AppFallback());
    }

    /** True for a path the app routes itself, such as {@code orders/123}. */
    static boolean isClientRoute(String path) {
        return !NOT_THE_APP.matcher(path).find();
    }

    private static final class AppFallback extends PathResourceResolver {
        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource file = super.getResource(resourcePath, location);
            if (file != null) {
                return file;
            }
            return isClientRoute(resourcePath) ? super.getResource(APP, location) : null;
        }
    }
}
