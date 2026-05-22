package com.dialect.service;

import com.dialect.vo.RegionProgressVO;
import java.util.List;
import java.util.Map;

public interface DialectMapService {
    
    List<RegionProgressVO> getRegionProgress(Long userId, String dialect);
    
    Map<String, Object> getMapData(String dialect);
}
