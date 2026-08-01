package com.pulsealert.core.routing;

import com.pulsealert.common.exception.ERCapacityExceededException;
import com.pulsealert.common.model.EmergencySeverity;
import com.pulsealert.core.domain.entity.Hospital;
import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

@Component
public class DijkstraRoutingEngine {

    private static final String ORIGIN_NODE_ID = "ORIGIN";

    private final RouteCalculator routeCalculator;

    public DijkstraRoutingEngine(RouteCalculator routeCalculator) {
        this.routeCalculator = routeCalculator;
    }

    public RouteResult findOptimalHospital(Point origin,
                                            List<Hospital> candidateHospitals,
                                            EmergencySeverity severity,
                                            Map<String, Double> trafficDelayMinutesByHospitalId) {
        if (candidateHospitals.isEmpty()) {
            throw new ERCapacityExceededException("No candidate hospitals available for routing");
        }

        HospitalNode originNode = new HospitalNode(ORIGIN_NODE_ID, null, origin);
        List<HospitalNode> hospitalNodes = candidateHospitals.stream()
                .map(h -> new HospitalNode(h.getId().toString(), h, h.getLocation()))
                .toList();

        List<HospitalNode> allNodes = new ArrayList<>();
        allNodes.add(originNode);
        allNodes.addAll(hospitalNodes);

        Map<String, HospitalNode> nodesById = new HashMap<>();
        for (HospitalNode node : allNodes) {
            nodesById.put(node.nodeId(), node);
        }

        Map<String, Double> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        Set<String> visited = new HashSet<>();

        for (HospitalNode node : allNodes) {
            distances.put(node.nodeId(), Double.POSITIVE_INFINITY);
        }
        distances.put(originNode.nodeId(), 0.0);

        PriorityQueue<String> queue = new PriorityQueue<>(Comparator.comparingDouble(distances::get));
        queue.add(originNode.nodeId());

        String bestReachableHospitalId = null;

        while (!queue.isEmpty()) {
            String currentId = queue.poll();
            if (visited.contains(currentId)) {
                continue;
            }
            visited.add(currentId);

            HospitalNode currentNode = nodesById.get(currentId);
            if (currentNode.hospital() != null && currentNode.hospital().hasCapacity()) {
                bestReachableHospitalId = currentId;
                break;
            }

            for (HospitalNode neighbor : allNodes) {
                if (neighbor.nodeId().equals(currentId) || visited.contains(neighbor.nodeId())) {
                    continue;
                }
                if (neighbor.hospital() == null) {
                    continue;
                }

                double trafficDelay = trafficDelayMinutesByHospitalId.getOrDefault(neighbor.nodeId(), 0.0);
                double edgeCost;
                try {
                    edgeCost = routeCalculator.computeEdgeCost(currentNode.location(), neighbor.hospital(), trafficDelay, severity);
                } catch (ERCapacityExceededException ex) {
                    continue;
                }

                double candidateDistance = distances.get(currentId) + edgeCost;
                if (candidateDistance < distances.get(neighbor.nodeId())) {
                    distances.put(neighbor.nodeId(), candidateDistance);
                    previous.put(neighbor.nodeId(), currentId);
                    queue.add(neighbor.nodeId());
                }
            }
        }

        if (bestReachableHospitalId == null) {
            throw new ERCapacityExceededException("No hospital with available ER capacity could be reached");
        }

        List<String> path = buildPath(previous, originNode.nodeId(), bestReachableHospitalId);
        Hospital selectedHospital = nodesById.get(bestReachableHospitalId).hospital();
        double totalCost = distances.get(bestReachableHospitalId);

        return new RouteResult(selectedHospital, totalCost, path);
    }

    private List<String> buildPath(Map<String, String> previous, String originId, String targetId) {
        LinkedList<String> path = new LinkedList<>();
        String current = targetId;
        while (current != null && !current.equals(originId)) {
            path.addFirst(current);
            current = previous.get(current);
        }
        path.addFirst(originId);
        return path;
    }

    public record RouteResult(Hospital selectedHospital, double totalCost, List<String> pathNodeIds) {
    }
}
