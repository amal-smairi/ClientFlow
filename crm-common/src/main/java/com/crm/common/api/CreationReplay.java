package com.crm.common.api;
/** A completed caller-owned receipt, returned without historic private fields. */
public final class CreationReplay extends RuntimeException {
 private static final long serialVersionUID=1L;
 private final long recordId;
 public CreationReplay(long recordId){super("The record was already created.");this.recordId=recordId;}
 public long getRecordId(){return recordId;}
}
