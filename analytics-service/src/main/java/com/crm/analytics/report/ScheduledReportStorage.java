package com.crm.analytics.report;

import com.crm.common.api.ApiException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The stateless Spring report encoder is a shared collaborator.")
public class ScheduledReportStorage {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(ScheduledReportStorage.class);
    private static final int LIMIT = 5 * 1024 * 1024;
    private final Path directory;
    private final ReportEngine engine;

    public ScheduledReportStorage(Environment environment, ReportEngine engine) {
        directory = Paths.get(environment.getProperty("crm.report-schedules.directory",
                environment.getProperty("CRM_REPORT_EXPORT_ROOT",environment.getProperty("CRM_REPORT_EXPORT_DIRECTORY",Paths.get(System.getProperty("user.dir"),".runtime","report-exports").toString())))).toAbsolutePath().normalize();
        this.engine = engine;
    }

    public byte[] csv(Map<String,Object> result) {
        Object rows = result.get("rows"), columns = result.get("columns");
        if (!(rows instanceof List) || !(columns instanceof List) || ((List<?>)rows).size() > 5000
                || ((List<?>)columns).isEmpty() || ((List<?>)columns).size() > 50) {
            throw new ApiException(422,"REPORT_EXPORT_LIMIT","Export supports at most 5000 rows and 50 columns.");
        }
        Map<String,Object> part = new LinkedHashMap<>();
        part.put("columns", columns);
        part.put("rows", Collections.emptyList());
        String heading = engine.csv(part);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        append(bytes, heading);
        for (Object row : (List<?>) rows) {
            if (!(row instanceof Map)) throw ApiException.invalid("The report result was invalid.");
            part.put("rows", Collections.singletonList(row));
            append(bytes, engine.csv(part).substring(heading.length()));
        }
        return bytes.toByteArray();
    }

    public String save(byte[] bytes) {
        if (bytes.length > LIMIT) throw new ApiException(422,"REPORT_EXPORT_LIMIT","Export supports at most 5 MB.");
        String filename = UUID.randomUUID() + ".csv";
        try {
            Files.createDirectories(directory);
            if (Files.isSymbolicLink(directory)) throw new IOException("Export directory is a symbolic link");
            try { Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------")); }
            catch (UnsupportedOperationException unsupported) { /* Use the platform's directory ACL. */ }
            Path target = path(filename);
            try { Files.createFile(target,PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))); }
            catch (UnsupportedOperationException unsupported) { Files.createFile(target); }
            Files.write(target, bytes, StandardOpenOption.WRITE);
            try { Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rw-------")); }
            catch (UnsupportedOperationException unsupported) { /* Use the platform's directory ACL. */ }
            return filename;
        } catch (IOException error) {
            try { Files.deleteIfExists(directory.resolve(filename)); } catch (IOException cleanup) { LOG.warn("Incomplete scheduled export cleanup failed ({}).",cleanup.getClass().getSimpleName()); }
            throw new ApiException(503,"REPORT_STORAGE_UNAVAILABLE","Export storage is temporarily unavailable.");
        }
    }

    public byte[] read(String filename, long expectedSize, String expectedHash) {
        try {
            Path target = path(filename);
            if (expectedSize < 0 || expectedSize > LIMIT || Files.isSymbolicLink(directory)
                    || Files.isSymbolicLink(target) || Files.size(target) != expectedSize) throw new IOException("Invalid export file");
            byte[] bytes = Files.readAllBytes(target);
            if (!hash(bytes).equals(expectedHash)) throw new IOException("Export checksum changed");
            return bytes;
        } catch (IOException error) {
            throw new ApiException(503,"REPORT_FILE_UNAVAILABLE","The persisted export is unavailable. Generate a new run.");
        }
    }

    public void remove(String filename) {
        if (filename == null) return;
        try { Files.deleteIfExists(path(filename)); } catch (IOException cleanup) { LOG.warn("Unpublished scheduled export cleanup failed ({}).",cleanup.getClass().getSimpleName()); }
    }

    public String hash(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder result = new StringBuilder();
            for (byte value : digest) result.append(String.format(Locale.ROOT,"%02x",value & 255));
            return result.toString();
        } catch (NoSuchAlgorithmException unavailable) { throw new IllegalStateException(unavailable); }
    }

    private Path path(String filename) {
        if (filename == null || !filename.matches("[a-f0-9-]{36}\\.csv")) throw ApiException.notFound();
        return directory.resolve(filename);
    }

    private void append(ByteArrayOutputStream output, String text) {
        if ((long)output.size() + text.length() > LIMIT) throw new ApiException(422,"REPORT_EXPORT_LIMIT","Export supports at most 5 MB.");
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if ((long)output.size() + bytes.length > LIMIT) throw new ApiException(422,"REPORT_EXPORT_LIMIT","Export supports at most 5 MB.");
        output.write(bytes,0,bytes.length);
    }
}
