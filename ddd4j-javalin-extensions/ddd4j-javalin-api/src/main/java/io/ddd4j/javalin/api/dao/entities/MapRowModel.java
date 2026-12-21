/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.dao.entities;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** 以列名索引单行查询结果。 */
@Data
@Accessors(chain = true)
@SuppressWarnings("serial")
public class MapRowModel implements Cloneable, Serializable {

    /** 以列名索引的字段值。 */
    private Map<String, String> row = new HashMap<String, String>();

}
