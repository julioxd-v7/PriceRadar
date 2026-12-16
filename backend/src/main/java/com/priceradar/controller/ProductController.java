package com.priceradar.controller;

import com.priceradar.dto.PageResponse;
import com.priceradar.dto.ProductDtos.*;
import com.priceradar.entity.MonitoringStatus;
import com.priceradar.security.CurrentUser;
import com.priceradar.service.ProductCheckFacade;
import com.priceradar.service.ProductService;
import com.priceradar.service.ProductService.ProductFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@Validated
@Tag(name = "Produtos", description = "Cadastro, monitoramento e histórico de preços")
@SecurityRequirement(name = "bearerAuth")
public class ProductController {

    private final ProductService productService;
    private final ProductCheckFacade checkFacade;

    public ProductController(ProductService productService, ProductCheckFacade checkFacade) {
        this.productService = productService;
        this.checkFacade = checkFacade;
    }

    @GetMapping
    @Operation(summary = "Lista os produtos do usuário com filtros e paginação")
    public PageResponse<ProductSummaryResponse> list(
            @Parameter(description = "Nome da loja") @RequestParam(required = false) String store,
            @Parameter(description = "ACTIVE ou PAUSED") @RequestParam(required = false) MonitoringStatus status,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @Parameter(description = "Somente produtos cujo preço caiu na última coleta")
            @RequestParam(required = false) Boolean onlyDrops,
            @Parameter(description = "Somente produtos com falhas de monitoramento")
            @RequestParam(required = false) Boolean withFailures,
            @Parameter(description = "Busca pelo nome") @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return productService.list(CurrentUser.id(),
                new ProductFilter(store, status, minPrice, maxPrice, onlyDrops, withFailures, search), pageable);
    }

    @GetMapping("/stores")
    @Operation(summary = "Lojas distintas dos produtos do usuário (para filtros)")
    public List<String> stores() {
        return productService.stores(CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um produto pela URL e realiza a primeira coleta")
    @ApiResponse(responseCode = "201", description = "Produto cadastrado")
    @ApiResponse(responseCode = "400", description = "URL inválida ou bloqueada")
    @ApiResponse(responseCode = "409", description = "Produto já monitorado")
    @ApiResponse(responseCode = "422", description = "Não foi possível extrair os dados da página")
    public ProductDetailResponse create(@Valid @RequestBody CreateProductRequest request) {
        return productService.create(CurrentUser.id(), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhes, estatísticas e notificações de um produto")
    public ProductDetailResponse detail(@PathVariable Long id) {
        return productService.detail(CurrentUser.id(), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita o nome e o preço-alvo")
    public ProductDetailResponse update(@PathVariable Long id, @Valid @RequestBody UpdateProductRequest request) {
        return productService.update(CurrentUser.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove o produto e todo o seu histórico")
    public void delete(@PathVariable Long id) {
        productService.delete(CurrentUser.id(), id);
    }

    @PatchMapping("/{id}/pause")
    @Operation(summary = "Pausa o monitoramento")
    public ProductSummaryResponse pause(@PathVariable Long id) {
        return productService.setStatus(CurrentUser.id(), id, MonitoringStatus.PAUSED);
    }

    @PatchMapping("/{id}/resume")
    @Operation(summary = "Reativa o monitoramento")
    public ProductSummaryResponse resume(@PathVariable Long id) {
        return productService.setStatus(CurrentUser.id(), id, MonitoringStatus.ACTIVE);
    }

    @PostMapping("/{id}/check")
    @Operation(summary = "Executa uma verificação imediata do preço")
    public CheckResponse check(@PathVariable Long id) {
        return checkFacade.checkNow(CurrentUser.id(), id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Histórico de preços (opcionalmente dos últimos N dias)")
    public List<PricePointResponse> history(@PathVariable Long id,
                                            @RequestParam(required = false) Integer days) {
        return productService.history(CurrentUser.id(), id, days);
    }
}
