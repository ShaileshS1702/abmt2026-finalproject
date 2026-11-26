package org.eqasim.core.simulation.mode_choice.utilities.variables;

public class BikeVariables implements BaseVariables {
	final public double travelTime_min;
	/** Average net gradient in percent. */
	final public double slope_pct;

	public BikeVariables(double travelTime_min, double slope_pct) {
		this.travelTime_min = travelTime_min;
		this.slope_pct = slope_pct;
	}
}
