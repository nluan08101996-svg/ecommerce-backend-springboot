package projectSem4.com.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import projectSem4.com.interceptor.ApiAuthInterceptor;
import projectSem4.com.interceptor.CheckLoginInterceptor;
import projectSem4.com.interceptor.DeviceInterceptor;

import projectSem4.com.interceptor.WebAuthInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	@Autowired
    private ApiAuthInterceptor apiAuthInterceptor;
    
    @Autowired
    private WebAuthInterceptor webAuthInterceptor;
    
    @Autowired
    private CheckLoginInterceptor checkLoginInterceptor;
    
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
    	
    	registry.addInterceptor(checkLoginInterceptor)
        .addPathPatterns("/**")
        .excludePathPatterns("/api/**", "/error", "/css/**", "/js/**",
        		"/images/**", "/webjars/**", "/static/**", "/assets/**",
        		"/favicon.ico","/uploads/**", 
				"/client/assets/**", "/client/script/**", "/client/style/**",
				"/admin/assets/**", "/admin/script/**", "/admin/style/**","/api/client/flashsales/**");
    	
        // API Interceptor - chỉ bắt /api/**
        registry.addInterceptor(apiAuthInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/**", "/api/public/**"
                		, "/api/category/**", "/api/home/**"
                		,"/api/products/**","/api/cart/**","/api/ghn/**","/api/health/**" );
        
        // Web Interceptor - bắt tất cả trừ /api/**
        registry.addInterceptor(webAuthInterceptor)
                .addPathPatterns(
                		"/admin/**", "/shipper/**", "/account/**","/registerSeller/**","/seller/**","/checkout/**","/chat/**","/refund/**",
                		"/client/chat/**")
                .excludePathPatterns("/api/**","/register", "/error", "/css/**", "/js/**",
                		"/images/**", "/webjars/**", "/static/**", "/assets/**",
        				"/admin/assets/**", "/favicon.ico", "/api/orders/**", "/api/auth/**", "/uploads/**", "/shop/**");
    }


	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		// ✅ map URL /uploads/** tới thư mục D:/uploads/

		registry.addResourceHandler("/uploads/**")
		.addResourceLocations(
				"file:///C:/data/uploads/",
				 "file:///C:/data/uploads/refund/",
				 "file:///C:/data/uploads/profile/"
		           ).setCachePeriod(3600);
	}
	
}
