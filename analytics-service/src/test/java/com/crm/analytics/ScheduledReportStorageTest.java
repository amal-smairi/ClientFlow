package com.crm.analytics;

import com.crm.analytics.report.*;
import com.crm.common.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class ScheduledReportStorageTest {
 @TempDir Path root;
 @Test void configuredPrivateRootPersistsExactBytesAndDetectsFileChanges()throws Exception{
  ScheduledReportStorage storage=new ScheduledReportStorage(new MockEnvironment().withProperty("CRM_REPORT_EXPORT_ROOT",root.toString()),new ReportEngine());
  byte[] bytes="\"name\"\r\n\"Stored CSV\"\r\n".getBytes(StandardCharsets.UTF_8);String filename=storage.save(bytes);
  assertTrue(Files.exists(root.resolve(filename)));assertArrayEquals(bytes,storage.read(filename,bytes.length,storage.hash(bytes)));
  Files.write(root.resolve(filename),"changed".getBytes(StandardCharsets.UTF_8));assertEquals(503,assertThrows(ApiException.class,()->storage.read(filename,bytes.length,storage.hash(bytes))).getStatus());
  assertThrows(ApiException.class,()->storage.read("../outside.csv",0,""));
 }
}
