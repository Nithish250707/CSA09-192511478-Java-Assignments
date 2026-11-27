package parking.service;

import java.time.LocalDate;
import parking.model.DayPass;

/** NEW: sells one-day passes and keeps their revenue separate from parking fees. */
public class PassCounter {
    private double sales;
    private int sold;
    public DayPass sell(LocalDate day) { sales += DayPass.PRICE; sold++; return new DayPass(day); }
    public double getSales() { return sales; }
    public int getSold() { return sold; }
}
