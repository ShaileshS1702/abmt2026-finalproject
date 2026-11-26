package org.eqasim.switzerland.ch_cmdp.mode_choice.utilities.predictors;


import org.eqasim.core.simulation.mode_choice.utilities.predictors.BikePredictor;
import org.eqasim.core.simulation.mode_choice.utilities.variables.BikeVariables;
import org.matsim.api.core.v01.Coord;
import org.matsim.api.core.v01.Scenario;
import org.matsim.api.core.v01.TransportMode;
import org.matsim.api.core.v01.network.Link;
import org.matsim.api.core.v01.population.Leg;
import org.matsim.api.core.v01.population.Person;
import org.matsim.api.core.v01.population.PlanElement;
import org.matsim.api.core.v01.population.Route;
import org.matsim.contribs.discrete_mode_choice.model.DiscreteModeChoiceTrip;
import org.matsim.core.router.TripStructureUtils;

import com.google.inject.Inject;

import java.util.List;


public class SwissBikePredictor extends BikePredictor {

    private final Scenario scenario;

    @Inject
    public SwissBikePredictor(Scenario scenario) {
        super();
        this.scenario = scenario;
    }

    @Override
    public BikeVariables predict(Person person, DiscreteModeChoiceTrip trip, List<? extends PlanElement> elements) {
        double travelTime_min = 0.0;

        for (Leg leg : TripStructureUtils.getLegs(elements)) {
            if (leg.getMode().equals(TransportMode.bike)) {
                travelTime_min += leg.getTravelTime().seconds() / 60.0;
            } else {
                if (!leg.getMode().equals(TransportMode.walk)) {
                    throw new IllegalStateException("Unexpected mode in bike chain: " + leg.getMode());
                }
            }
        }
        // what I can do here, is to get the distance, and then use the average speed to get the travel time.
        // I should cap the distance,
        // I should include the gradient impact, whether on the speed, or on the distance
        // maybe, I'll need to implement a cost penalty for the bikes' routing, penalizing using highways and high gradient roads

        double slope_pct = calculateSlopePct(elements);

        return new BikeVariables(travelTime_min, slope_pct);
    }

    /**
     * Average net gradient of the bike legs in percent. Independent of the
     * travel time calculation. Legs without a usable route or elevation are
     * skipped, and the result is never NaN.
     */
    private double calculateSlopePct(List<? extends PlanElement> elements) {
        double netElevationChange_m = 0.0;
        double distance_m = 0.0;

        for (Leg leg : TripStructureUtils.getLegs(elements)) {
            if (!leg.getMode().equals(TransportMode.bike)) {
                continue;
            }

            Route route = leg.getRoute();
            if (route == null || route.getStartLinkId() == null || route.getEndLinkId() == null) {
                continue;
            }

            Link startLink = scenario.getNetwork().getLinks().get(route.getStartLinkId());
            Link endLink = scenario.getNetwork().getLinks().get(route.getEndLinkId());
            if (startLink == null || endLink == null) {
                continue;
            }

            double distance = route.getDistance();
            if (Double.isNaN(distance) || distance <= 0.0) {
                // Without a valid distance the slope cannot be expressed.
                continue;
            }

            distance_m += distance;

            double startZ = elevationOrNaN(startLink.getFromNode().getCoord());
            double endZ = elevationOrNaN(endLink.getToNode().getCoord());
            if (!Double.isNaN(startZ) && !Double.isNaN(endZ)) {
                netElevationChange_m += endZ - startZ;
            }
        }

        return distance_m > 0.0 ? netElevationChange_m / distance_m * 100.0 : 0.0;
    }

    /**
     * Returns the elevation of a coordinate, or NaN if it is not available.
     * A missing Z coordinate or the 0.0 sentinel used for unobserved nodes
     * (see BikeGradientBasedLinkSpeedCalculator) is treated as unknown, in
     * which case the corresponding elevation delta is ignored.
     */
    private static double elevationOrNaN(Coord coord) {
        if (coord == null || !coord.hasZ()) {
            return Double.NaN;
        }

        double z = coord.getZ();
        if (z == 0.0 || !Double.isFinite(z)) {
            return Double.NaN;
        }

        return z;
    }
}
/**
 * Literature / References:
 * - https://pubmed.ncbi.nlm.nih.gov/16195043/ : they found 1m vertically <=> 8m horizontally
 * - https://www.sciencedirect.com/science/article/pii/S0967070X10000399 : very nice and simple model,
 *   the speed of the vehicle depends on the gradient. This is the model I can fit from their data:
 *   Speed = 5.90 + -0.3191 * Gradient + -0.010237 * Gradient^2
 *   Gradient here is in percentage. I can clip these values by 2.5 and 7.5 m/s
 */
