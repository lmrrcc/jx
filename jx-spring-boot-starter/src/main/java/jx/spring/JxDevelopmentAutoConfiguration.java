package jx.spring;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/** Optional Servlet development integration. Production has no proxy or process
 * endpoint unless the host explicitly sets jx.development.frontend-origin.
 * Existing controllers and security filters retain their normal precedence. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "jx.development", name = "frontend-origin")
public final class JxDevelopmentAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(name = "jxDevelopmentAssets")
    DevelopmentAssets jxDevelopmentAssets(Environment environment) {
        if (!environment.getProperty("server.servlet.context-path", "").isEmpty())
            throw new IllegalArgumentException("JX development currently requires the root servlet context");
        return new DevelopmentAssets(environment.getRequiredProperty("jx.development.frontend-origin"));
    }
}
