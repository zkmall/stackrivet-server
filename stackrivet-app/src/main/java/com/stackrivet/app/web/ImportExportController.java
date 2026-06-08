package com.stackrivet.app.web;

import com.stackrivet.common.web.R;
import com.stackrivet.importexport.ImportExportFormat;
import com.stackrivet.importexport.TabularData;
import com.stackrivet.importexport.TabularExporter;
import com.stackrivet.importexport.TabularImporter;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Generic tabular import/export over HTTP. {@code export} serializes a
 * {@link TabularData} payload to a downloadable CSV/XLSX; {@code parse} reads an uploaded CSV/XLSX
 * back into {@link TabularData}. Business modules call the exporter/importer directly; this is the
 * format-agnostic HTTP surface.
 */
@RestController
@RequestMapping("/api/v1/import-export")
public class ImportExportController {

    private final TabularExporter exporter = new TabularExporter();
    private final TabularImporter importer = new TabularImporter();

    @PostMapping("/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> export(@RequestParam(defaultValue = "xlsx") String format,
                                           @RequestBody TabularData data) {
        ImportExportFormat fmt = ImportExportFormat.fromExtension(format);
        byte[] bytes = exporter.export(data, fmt);
        ContentDisposition cd = ContentDisposition.attachment().filename("export." + fmt.extension()).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .contentType(MediaType.parseMediaType(fmt.mimeType()))
                .body(new ByteArrayResource(bytes));
    }

    @PostMapping("/parse")
    @PreAuthorize("isAuthenticated()")
    public R<TabularData> parse(@RequestParam(defaultValue = "csv") String format,
                                @RequestParam("file") MultipartFile file) throws IOException {
        ImportExportFormat fmt = ImportExportFormat.fromExtension(format);
        try (var in = file.getInputStream()) {
            return R.ok(importer.read(in, fmt));
        }
    }
}
