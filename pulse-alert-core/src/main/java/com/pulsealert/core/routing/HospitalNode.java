package com.pulsealert.core.routing;

import com.pulsealert.core.domain.entity.Hospital;
import org.locationtech.jts.geom.Point;

public record HospitalNode(String nodeId, Hospital hospital, Point location) {

    public boolean isOrigin() {
        return hospital == null;
    }
}
