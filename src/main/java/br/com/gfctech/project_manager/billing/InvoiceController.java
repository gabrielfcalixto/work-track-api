package br.com.gfctech.project_manager.billing;

import java.time.YearMonth;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/invoices")
@Tag(name = "Faturamento e NFS-e")
public class InvoiceController {

    private final InvoiceService service;

    public InvoiceController(InvoiceService service) {
        this.service = service;
    }

    @GetMapping
    public List<InvoiceDTO> list(@RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) String month) {
        return service.search(status, month);
    }

    @GetMapping("/{id}")
    public InvoiceDTO get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/preview")
    @Operation(summary = "Prévia do fechamento", description = "Mostra itens e valores sem gravar nada.")
    public InvoicePreview preview(@RequestParam Long clientId, @RequestParam YearMonth month) {
        return service.preview(clientId, month);
    }

    @PostMapping("/close")
    @Operation(summary = "Fecha o mês de um cliente",
            description = "Gera a fatura e dispara, de forma assíncrona, a emissão da NFS-e e o envio por e-mail. "
                    + "Mande um Idempotency-Key único por tentativa de fechamento: repetir a chave devolve a mesma fatura.")
    public InvoiceDTO close(@Valid @RequestBody CloseInvoiceRequest request,
            @Parameter(description = "UUID gerado pelo cliente")
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 80) String idempotencyKey) {
        return service.close(request.clientId(), YearMonth.parse(request.month()), idempotencyKey);
    }

    @PostMapping("/{id}/retry-nfse")
    @PreAuthorize("hasRole('ADMIN')")
    public InvoiceDTO retryNfse(@PathVariable Long id) {
        return service.retryNfse(id);
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        InvoiceService.PdfFile file = service.pdf(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(file.content());
    }
}
