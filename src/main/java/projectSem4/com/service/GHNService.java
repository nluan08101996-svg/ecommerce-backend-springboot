package projectSem4.com.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import projectSem4.com.model.entities.Address;
import projectSem4.com.model.entities.Addresses;
import projectSem4.com.model.entities.User;
import projectSem4.com.model.modelViews.CartItemView;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.service.admin.ShopService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
@Service
public class GHNService {
	@Value("${ghn.token}")
    private String token;

    @Value("${ghn.shop-id}")
    private String shopId;

    @Value("${ghn.base-url}")
    private String baseUrl;
    
    @Value("${ghn.defaultFromDistrictId}")
    private int defaultFromDistrictId;

    private final RestTemplate restTemplate;
    
    @Autowired 
    private ShopService shopService;

    public GHNService(RestTemplateBuilder builder) {
        this.restTemplate = builder.build();
    }
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private HttpHeaders defaultHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Token", token);
        headers.set("ShopId", shopId);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    public String getProvinces() {
        String url = baseUrl + "/master-data/province";
        HttpEntity<Void> entity = new HttpEntity<>(defaultHeaders());
        return restTemplate.exchange(url, HttpMethod.GET, entity, String.class).getBody();
    }

    public String getDistricts(int provinceId) {
        String url = baseUrl + "/master-data/district";
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(Map.of("province_id", provinceId), defaultHeaders());
        return restTemplate.exchange(url, HttpMethod.POST, entity, String.class).getBody();
    }

    public String getWards(int districtId) {
        String url = baseUrl + "/master-data/ward";
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(Map.of("district_id", districtId), defaultHeaders());
        return restTemplate.exchange(url, HttpMethod.POST, entity, String.class).getBody();
    }

    public String calculateFee(int fromDistrict, int toDistrict, String toWardCode, int weight, int value) {
        String url = baseUrl + "/v2/shipping-order/fee";

        Map<String, Object> body = new HashMap<>();
        body.put("service_type_id", 2);
        body.put("from_district_id", fromDistrict);
        body.put("to_district_id", toDistrict);
        body.put("to_ward_code", toWardCode);
        body.put("weight", weight);
        body.put("cod_value", value);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, defaultHeaders());
        return restTemplate.exchange(url, HttpMethod.POST, entity, String.class).getBody();
    }
    
    

    public String getOrderDetail(String orderCode) {
        String url = baseUrl + "/v2/shipping-order/detail";
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(Map.of("order_code", orderCode), defaultHeaders());
        return restTemplate.exchange(url, HttpMethod.POST, entity, String.class).getBody();
    }

    public String cancelOrder(String orderCode) {
        String url = baseUrl + "/v2/switch-status/cancel";
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(Map.of("order_codes", new String[]{orderCode}), defaultHeaders());
        return restTemplate.exchange(url, HttpMethod.POST, entity, String.class).getBody();
    }
}
