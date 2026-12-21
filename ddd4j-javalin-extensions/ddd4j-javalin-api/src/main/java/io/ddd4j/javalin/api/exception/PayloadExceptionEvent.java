/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.exception;

import org.springframework.context.ApplicationEvent;
import org.springframework.util.Assert;

/** 向应用事件监听器传递异常。 */
@SuppressWarnings("serial")
public class PayloadExceptionEvent extends ApplicationEvent {

    /** 触发事件的异常。 */
    private final Exception payload;

    /**
     * Create a new PayloadExceptionEvent.
     *
     * @param source  the object on which the event initially occurred (never {@code null})
     * @param payload the Exception object (never {@code null})
     */
    public PayloadExceptionEvent(Object source, Exception payload) {
        super(source);
        Assert.notNull(payload, "Payload must not be null");
        this.payload = payload;
    }

    /**
     * Return the payload of the event.
     * @return 触发事件的异常
     */
    public Exception getPayload() {
        return this.payload;
    }

}
