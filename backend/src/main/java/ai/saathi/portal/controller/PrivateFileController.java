package ai.saathi.portal.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.service.IdentityVerificationService;

@RestController
@RequestMapping("/api/v1/private-files")
public class PrivateFileController {
    private final IdentityVerificationService identityVerificationService;

    public PrivateFileController(IdentityVerificationService identityVerificationService) {
        this.identityVerificationService = identityVerificationService;
    }

    @GetMapping("/{token}")
    public ResponseEntity<byte[]> download(@PathVariable String token) throws IOException {
        IdentityVerificationService.PrivateFileContent content =
                identityVerificationService.consumeAccessLink(token);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(content.contentType()));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(content.downloadName(), StandardCharsets.UTF_8)
                .build());
        headers.setCacheControl("no-store");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Referrer-Policy", "no-referrer");
        return ResponseEntity.ok().headers(headers).body(content.bytes());
    }
}
