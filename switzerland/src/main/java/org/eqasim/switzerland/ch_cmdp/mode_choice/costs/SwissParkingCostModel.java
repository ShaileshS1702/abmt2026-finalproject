package org.eqasim.switzerland.ch_cmdp.mode_choice.costs;

import org.eqasim.core.simulation.mode_choice.utilities.variables.CarVariables;
import org.eqasim.switzerland.ch_cmdp.mode_choice.parameters.SwissCostParameters;
import org.eqasim.switzerland.ch_cmdp.mode_choice.utilities.estimators.Utils;
import org.matsim.contribs.discrete_mode_choice.model.DiscreteModeChoiceTrip;

public class SwissParkingCostModel {
    private final SwissCostParameters parameters;

    public SwissParkingCostModel(SwissCostParameters costParameters) {
        parameters = costParameters;
    }

    public double getParkingPrice_CFH(DiscreteModeChoiceTrip trip, CarVariables variables){

        double startPayHour = 0.0;
        double endPayHour = 24.0;
        if (Utils.destinationIsNone(trip) || Utils.destinationIsRural(trip) || Utils.destinationIsHome(trip)){
            return 0.0;
        }

        double travelTime = variables.travelTime_min * 60.0;
        double tripArrivalTime = trip.getDepartureTime() + travelTime;
        if (tripArrivalTime > endPayHour * 3600.0){
            return 0.0; // No parking costs after 7pm
        }

        double unpaidDuration = 0.0;
        if (tripArrivalTime< startPayHour * 3600.0){
            unpaidDuration += (startPayHour * 3600.0 - tripArrivalTime); // Assume arrival at 6am if arriving earlier
        }

        double parkingDuration;
        if (trip.getDestinationActivity().getEndTime().isDefined()) {
            parkingDuration = Math.max(trip.getDestinationActivity().getEndTime().seconds() - tripArrivalTime, 0.0);
        } else if (trip.getDestinationActivity().getMaximumDuration().isDefined()) {
            parkingDuration = trip.getDestinationActivity().getMaximumDuration().seconds();
        } else {
            parkingDuration = 3600.0; // Default to 1 hour if no time info is available
        }

        double departureTime = tripArrivalTime + parkingDuration;
        if (departureTime < startPayHour * 3600.0){
            return 0.0; // No parking costs if parked before 8am
        }
        if (departureTime > endPayHour * 3600.0){
            unpaidDuration += (departureTime - endPayHour * 3600.0); // don't pay for parking after 7pm
        }

        parkingDuration = Math.max(parkingDuration - unpaidDuration, 0.0);
        double parking_duration_h = Math.min(parkingDuration / 3600.0, endPayHour - startPayHour) ; // Cap parking duration at 11 hours (from 8am to 7pm), this should never happen due to previous checks

        double parkingPrice_CHF;
        if (Utils.destinationIsUrban(trip)){
            parkingPrice_CHF = parameters.urbanParkingCost_CHF_h * (parking_duration_h - 0.0);
        } else if (Utils.destinationIsUrbanCore(trip)){
            parkingPrice_CHF = parameters.urbancoreParkingCost_CHF_h * (parking_duration_h - 0.0);
        } else if (Utils.destinationIsSuburban(trip)){
            parkingPrice_CHF = parameters.suburbanParkingCost_CHF_h * (parking_duration_h - 0.0);
        } else {
            parkingPrice_CHF = 0.0;
        }

        double lowOvernightParkingCost_CHF_h = 0.5;
        parkingPrice_CHF += unpaidDuration / 3600.0 * lowOvernightParkingCost_CHF_h;
        double parkingPriceIncrease = 5.0; // This is a placeholder for any future increase factor
        parkingPrice_CHF *= parkingPriceIncrease;
                // if destination is work, we apply the reduction factor
        if (Utils.destinationIsWork(trip)) {
            //parkingPrice_CHF *= parameters.parkingPriceReductionForWork;
        }

        return parkingPrice_CHF;
    }
}
