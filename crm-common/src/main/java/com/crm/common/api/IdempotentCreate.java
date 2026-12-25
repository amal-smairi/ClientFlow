package com.crm.common.api;
import java.lang.annotation.*;
/** Encloses creation and its receipt in the same database transaction. */
@Target(ElementType.METHOD) @Retention(RetentionPolicy.RUNTIME)
public @interface IdempotentCreate {}
