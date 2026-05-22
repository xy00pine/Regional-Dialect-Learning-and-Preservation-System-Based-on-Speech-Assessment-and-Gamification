package com.dialect.vo;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RegionProgressVO {
    private String regionCode;
    private String regionName;
    private String variant;
    private String variantName;
    private Boolean learned;
    private Boolean adjacent;
    private Integer progress;
}
