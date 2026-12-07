package br.com.leaosomogyi.lkd.injecaodependencia.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import br.com.leaosomogyi.lkd.injecaodependencia.config.OpenApiConfig;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.PriceQuoteResponse;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.ProductRequest;
import br.com.leaosomogyi.lkd.injecaodependencia.dto.ProductResponse;
import br.com.leaosomogyi.lkd.injecaodependencia.service.PricingService;
import br.com.leaosomogyi.lkd.injecaodependencia.service.ProductService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

/**
 * CRUD do catálogo + cotação de preço por política (peça 3).
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;
    private final PricingService pricingService;

    public ProductController(ProductService service, PricingService pricingService) {
        this.service = service;
        this.pricingService = pricingService;
    }

    @GetMapping
    public List<ProductResponse> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable("id") String id) {
        return service.findById(id);
    }

    /** Peça 3: {@code ?policy=} escolhe o bean {@code PricingPolicy} pelo nome; ausente = {@code regular}. */
    @GetMapping("/{id}/price")
    public PriceQuoteResponse price(
            @PathVariable("id") String id,
            @Parameter(description = "Chave da política de preço (nome do bean). Ausente ou vazia = regular. "
                    + "A black-friday só existe se app.pricing.black-friday.enabled=true.",
                    schema = @Schema(type = "string", allowableValues = {"regular", "black-friday", "clearance"}))
            @RequestParam(name = "policy", required = false) String policy) {
        return pricingService.quote(id, policy);
    }

    @PostMapping
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ProductResponse update(@PathVariable("id") String id, @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ApiResponse(responseCode = "204", description = "No Content")
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ResponseEntity<Void> delete(@PathVariable("id") String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
