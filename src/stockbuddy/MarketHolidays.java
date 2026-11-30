package stockbuddy;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stock-market holidays and early closes for the 16 big markets.
 *
 * - USA, Canada, Brazil, UK, Germany, France / Eurozone and Australia follow fixed rules (Easter, "3rd Monday of
 *   January", weekend substitutes...), so they're calculated for any year.
 * - Japan, China, Hong Kong, South Korea, Taiwan and India depend on the moon calendar or on yearly government
 *   decisions, so they come from the exchanges' published calendars (end of 2026 and 2027). Dates the exchange had not
 *   published yet are marked "estimated". For years after the table, those markets only know weekends.
 */
public final class MarketHolidays {

    /** A day when a market is closed, or closes early. */
    public static final class Day {
        public final LocalDate date;
        public final String name;          // English; translate with I18n.tr when showing it
        public final LocalTime earlyClose; // null = closed all day
        public final boolean estimated;    // true = the exchange hadn't confirmed it yet
        Day(LocalDate date, String name, LocalTime earlyClose, boolean estimated) {
            this.date = date; this.name = name; this.earlyClose = earlyClose; this.estimated = estimated;
        }
        public boolean closedAllDay() { return earlyClose == null; }
        /** The holiday's name in the user's language. */
        public String label() {
            String sub = " (substitute)";
            return name.endsWith(sub) ? I18n.tr(name.substring(0, name.length() - sub.length())) + I18n.tr(sub) : I18n.tr(name);
        }
    }

    /** The markets with a table: last year the table covers. */
    private static final int TABLE_LAST_YEAR = 2027;
    private static final Map<String, List<Day>> TABLE = new HashMap<>();

    private MarketHolidays() {}

    /** Which holiday calendar a market (index symbol) uses. */
    public static String calendarOf(String symbol) {
        switch (symbol) {
            case "^GSPC": case "^IXIC": case "^DJI": return "US";
            case "^GSPTSE": return "CA";
            case "^BVSP": return "BR";
            case "^FTSE": return "UK";
            case "^GDAXI": return "DE";
            case "^FCHI": case "^STOXX50E": return "FR";
            case "^N225": return "JP";
            case "000001.SS": return "CN";
            case "^HSI": return "HK";
            case "^BSESN": return "IN";
            case "^KS11": return "KR";
            case "^TWII": return "TW";
            case "^AXJO": return "AU";
            default: return "US";
        }
    }

    /** The holiday or early close for this market on this (local) date, or null for a normal trading day. */
    public static Day on(String symbol, LocalDate date) {
        String cal = calendarOf(symbol);
        for (Day d : year(cal, date.getYear())) if (d.date.equals(date)) return d;
        return null;
    }

    /** True if the market trades at all on this date (weekday and not a full-day holiday). */
    public static boolean isTradingDay(String symbol, LocalDate date) {
        if (weekend(date)) return false;
        Day d = on(symbol, date);
        return d == null || !d.closedAllDay();
    }

    /** The next trading day after the given date. */
    public static LocalDate nextTradingDay(String symbol, LocalDate date) {
        LocalDate d = date.plusDays(1);
        for (int i = 0; i < 30 && !isTradingDay(symbol, d); i++) d = d.plusDays(1);
        return d;
    }

    /** The last trading day on or before the given date (e.g. options that would expire on a holiday expire the day before). */
    public static LocalDate tradingDayOnOrBefore(String symbol, LocalDate date) {
        LocalDate d = date;
        for (int i = 0; i < 30 && !isTradingDay(symbol, d); i++) d = d.minusDays(1);
        return d;
    }

    /** Holidays and early closes of this market from 'from' for 'days' days (weekdays only). */
    public static List<Day> upcoming(String symbol, LocalDate from, int days) {
        List<Day> out = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = from.plusDays(i);
            if (weekend(d)) continue;
            Day h = on(symbol, d);
            if (h != null) out.add(h);
        }
        return out;
    }

    /** True when this market's calendar for that year comes from a table that ends before the year. */
    public static boolean unknownYear(String symbol, int year) {
        String cal = calendarOf(symbol);
        return TABLE.containsKey(cal) && year > TABLE_LAST_YEAR;
    }

    static boolean weekend(LocalDate d) {
        return d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    // ------------------------------------------------------------------ rules

    private static final Map<String, List<Day>> CACHE = new HashMap<>();

    private static synchronized List<Day> year(String cal, int y) {
        String key = cal + y;
        List<Day> c = CACHE.get(key);
        if (c != null) return c;
        List<Day> out = new ArrayList<>();
        LocalDate easter = easter(y);
        LocalTime t13 = LocalTime.of(13, 0);
        switch (cal) {
            case "US":
                // New Year's Day on a Saturday is NOT moved to Friday Dec 31 (NYSE rule 7.2)
                LocalDate ny = LocalDate.of(y, 1, 1);
                if (ny.getDayOfWeek() == DayOfWeek.SUNDAY) ny = ny.plusDays(1);
                if (!weekend(ny)) add(out, ny, "New Year's Day");
                add(out, nth(y, 1, DayOfWeek.MONDAY, 3), "Martin Luther King Jr. Day");
                add(out, nth(y, 2, DayOfWeek.MONDAY, 3), "Presidents' Day");
                add(out, easter.minusDays(2), "Good Friday");
                add(out, last(y, 5, DayOfWeek.MONDAY), "Memorial Day");
                add(out, observed(LocalDate.of(y, 6, 19)), "Juneteenth");
                LocalDate jul4 = observed(LocalDate.of(y, 7, 4));
                add(out, jul4, "Independence Day");
                add(out, nth(y, 9, DayOfWeek.MONDAY, 1), "Labor Day");
                LocalDate thanks = nth(y, 11, DayOfWeek.THURSDAY, 4);
                add(out, thanks, "Thanksgiving");
                LocalDate xmas = observed(LocalDate.of(y, 12, 25));
                add(out, xmas, "Christmas");
                // Early closes at 1:00 pm New York time
                LocalDate jul3 = LocalDate.of(y, 7, 3);
                if (jul3.getDayOfWeek().getValue() <= 4 && !jul3.equals(jul4)) early(out, jul3, "Day before Independence Day", t13);
                early(out, thanks.plusDays(1), "Day after Thanksgiving", t13);
                LocalDate eve = LocalDate.of(y, 12, 24);
                if (eve.getDayOfWeek().getValue() <= 4 && !eve.equals(xmas)) early(out, eve, "Christmas Eve", t13);
                break;
            case "CA":
                add(out, observed2(LocalDate.of(y, 1, 1)), "New Year's Day");
                add(out, nth(y, 2, DayOfWeek.MONDAY, 3), "Family Day");
                add(out, easter.minusDays(2), "Good Friday");
                add(out, LocalDate.of(y, 5, 24).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), "Victoria Day");
                add(out, observed2(LocalDate.of(y, 7, 1)), "Canada Day");
                add(out, nth(y, 8, DayOfWeek.MONDAY, 1), "Civic Holiday");
                add(out, nth(y, 9, DayOfWeek.MONDAY, 1), "Labour Day");
                add(out, nth(y, 10, DayOfWeek.MONDAY, 2), "Thanksgiving");
                christmasAndBoxing(out, y);
                early(out, LocalDate.of(y, 12, 24), "Christmas Eve", t13);
                break;
            case "BR":
                add(out, LocalDate.of(y, 1, 1), "New Year's Day");
                add(out, easter.minusDays(48), "Carnival");
                add(out, easter.minusDays(47), "Carnival");
                add(out, easter.minusDays(2), "Good Friday");
                add(out, LocalDate.of(y, 4, 21), "Tiradentes Day");
                add(out, LocalDate.of(y, 5, 1), "Labour Day");
                add(out, easter.plusDays(60), "Corpus Christi");
                add(out, LocalDate.of(y, 9, 7), "Independence Day");
                add(out, LocalDate.of(y, 10, 12), "Our Lady of Aparecida");
                add(out, LocalDate.of(y, 11, 2), "All Souls' Day");
                add(out, LocalDate.of(y, 11, 15), "Republic Day");
                add(out, LocalDate.of(y, 11, 20), "Black Consciousness Day");
                add(out, LocalDate.of(y, 12, 24), "Christmas Eve");
                add(out, LocalDate.of(y, 12, 25), "Christmas");
                add(out, LocalDate.of(y, 12, 31), "New Year's Eve");
                break;
            case "UK":
                add(out, observed2(LocalDate.of(y, 1, 1)), "New Year's Day");
                add(out, easter.minusDays(2), "Good Friday");
                add(out, easter.plusDays(1), "Easter Monday");
                add(out, nth(y, 5, DayOfWeek.MONDAY, 1), "Early May bank holiday");
                add(out, last(y, 5, DayOfWeek.MONDAY), "Spring bank holiday");
                add(out, last(y, 8, DayOfWeek.MONDAY), "Summer bank holiday");
                christmasAndBoxing(out, y);
                early(out, LocalDate.of(y, 12, 24), "Christmas Eve", LocalTime.of(12, 30));
                early(out, LocalDate.of(y, 12, 31), "New Year's Eve", LocalTime.of(12, 30));
                break;
            case "DE":
                add(out, LocalDate.of(y, 1, 1), "New Year's Day");
                add(out, easter.minusDays(2), "Good Friday");
                add(out, easter.plusDays(1), "Easter Monday");
                add(out, LocalDate.of(y, 5, 1), "Labour Day");
                add(out, LocalDate.of(y, 12, 24), "Christmas Eve");
                add(out, LocalDate.of(y, 12, 25), "Christmas");
                add(out, LocalDate.of(y, 12, 26), "Boxing Day");
                add(out, LocalDate.of(y, 12, 31), "New Year's Eve");
                break;
            case "FR":
                add(out, LocalDate.of(y, 1, 1), "New Year's Day");
                add(out, easter.minusDays(2), "Good Friday");
                add(out, easter.plusDays(1), "Easter Monday");
                add(out, LocalDate.of(y, 5, 1), "Labour Day");
                add(out, LocalDate.of(y, 12, 25), "Christmas");
                add(out, LocalDate.of(y, 12, 26), "Boxing Day");
                early(out, LocalDate.of(y, 12, 24), "Christmas Eve", LocalTime.of(14, 5));
                early(out, LocalDate.of(y, 12, 31), "New Year's Eve", LocalTime.of(14, 5));
                break;
            case "AU":
                add(out, observed2(LocalDate.of(y, 1, 1)), "New Year's Day");
                add(out, observed2(LocalDate.of(y, 1, 26)), "Australia Day");
                add(out, easter.minusDays(2), "Good Friday");
                add(out, easter.plusDays(1), "Easter Monday");
                add(out, LocalDate.of(y, 4, 25), "Anzac Day");
                add(out, nth(y, 6, DayOfWeek.MONDAY, 2), "King's Birthday");
                christmasAndBoxing(out, y);
                early(out, LocalDate.of(y, 12, 24), "Christmas Eve", LocalTime.of(14, 10));
                early(out, LocalDate.of(y, 12, 31), "New Year's Eve", LocalTime.of(14, 10));
                break;
            default:
                List<Day> t = TABLE.get(cal);
                if (t != null) for (Day d : t) if (d.date.getYear() == y) out.add(d);
        }
        out.removeIf(d -> weekend(d.date) || d.date.getYear() != y);
        CACHE.put(key, out);
        return out;
    }

    private static void add(List<Day> out, LocalDate d, String name) {
        for (Day x : out) if (x.date.equals(d)) return;
        out.add(new Day(d, name, null, false));
    }

    private static void early(List<Day> out, LocalDate d, String name, LocalTime close) {
        for (Day x : out) if (x.date.equals(d)) return;   // already a full holiday
        out.add(new Day(d, name, close, false));
    }

    /** US style: Saturday holiday -> Friday, Sunday -> Monday. */
    private static LocalDate observed(LocalDate d) {
        if (d.getDayOfWeek() == DayOfWeek.SATURDAY) return d.minusDays(1);
        if (d.getDayOfWeek() == DayOfWeek.SUNDAY) return d.plusDays(1);
        return d;
    }

    /** UK / Canada / Australia style: weekend holiday -> next Monday. */
    private static LocalDate observed2(LocalDate d) {
        return weekend(d) ? d.with(TemporalAdjusters.next(DayOfWeek.MONDAY)) : d;
    }

    /** Christmas and Boxing Day with the UK/Canada/Australia weekend rule (Sat 25 -> Mon 27 + Tue 28). */
    private static void christmasAndBoxing(List<Day> out, int y) {
        LocalDate xmas = LocalDate.of(y, 12, 25), box = LocalDate.of(y, 12, 26);
        DayOfWeek w = xmas.getDayOfWeek();
        if (w == DayOfWeek.SATURDAY) { add(out, xmas.plusDays(2), "Christmas"); add(out, xmas.plusDays(3), "Boxing Day"); }
        else if (w == DayOfWeek.SUNDAY) { add(out, xmas.plusDays(2), "Christmas"); add(out, box, "Boxing Day"); }
        else if (w == DayOfWeek.FRIDAY) { add(out, xmas, "Christmas"); add(out, xmas.plusDays(3), "Boxing Day"); }
        else { add(out, xmas, "Christmas"); add(out, box, "Boxing Day"); }
    }

    private static LocalDate nth(int y, int month, DayOfWeek dow, int n) {
        return LocalDate.of(y, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(n, dow));
    }

    private static LocalDate last(int y, int month, DayOfWeek dow) {
        return LocalDate.of(y, month, 1).with(TemporalAdjusters.lastInMonth(dow));
    }

    /** Western Easter Sunday (anonymous Gregorian algorithm). */
    static LocalDate easter(int y) {
        int a = y % 19, b = y / 100, c = y % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451, month = (h + l - 7 * m + 114) / 31, day = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(y, month, day);
    }

    // ------------------------------------------------------------------ tables (from the exchanges' calendars)

    private static void t(String cal, String date, String name) { t(cal, date, name, null, false); }

    private static void est(String cal, String date, String name) { t(cal, date, name, null, true); }

    private static void t(String cal, String date, String name, String earlyClose, boolean estimated) {
        List<Day> l = TABLE.get(cal);
        if (l == null) { l = new ArrayList<>(); TABLE.put(cal, l); }
        l.add(new Day(LocalDate.parse(date), name, earlyClose == null ? null : LocalTime.parse(earlyClose), estimated));
    }

    static {
        // Japan (JPX). Japanese holidays need the equinoxes and substitute-day rules, so they're listed.
        for (String[] d : new String[][]{
                {"2026-01-01", "New Year holidays"}, {"2026-01-02", "New Year holidays"}, {"2026-01-12", "Coming of Age Day"},
                {"2026-02-11", "National Foundation Day"}, {"2026-02-23", "Emperor's Birthday"}, {"2026-03-20", "Vernal Equinox Day"},
                {"2026-04-29", "Showa Day"}, {"2026-05-04", "Greenery Day"}, {"2026-05-05", "Children's Day"}, {"2026-05-06", "Constitution Day (substitute)"},
                {"2026-07-20", "Marine Day"}, {"2026-08-11", "Mountain Day"}, {"2026-09-21", "Respect for the Aged Day"}, {"2026-09-22", "National holiday"},
                {"2026-09-23", "Autumnal Equinox Day"}, {"2026-10-12", "Sports Day"}, {"2026-11-03", "Culture Day"}, {"2026-11-23", "Labor Thanksgiving Day"},
                {"2026-12-31", "New Year's Eve"},
                {"2027-01-01", "New Year holidays"}, {"2027-01-11", "Coming of Age Day"}, {"2027-02-11", "National Foundation Day"},
                {"2027-02-23", "Emperor's Birthday"}, {"2027-03-22", "Vernal Equinox Day"}, {"2027-04-29", "Showa Day"}, {"2027-05-03", "Constitution Day"},
                {"2027-05-04", "Greenery Day"}, {"2027-05-05", "Children's Day"}, {"2027-07-19", "Marine Day"}, {"2027-08-11", "Mountain Day"},
                {"2027-09-20", "Respect for the Aged Day"}, {"2027-09-23", "Autumnal Equinox Day"}, {"2027-10-11", "Sports Day"}, {"2027-11-03", "Culture Day"},
                {"2027-11-23", "Labor Thanksgiving Day"}, {"2027-12-31", "New Year's Eve"}})
            t("JP", d[0], d[1]);

        // Hong Kong (HKEX circulars; 2027 = SEHK CT/077/26). Half days close at 12:00.
        for (String[] d : new String[][]{
                {"2026-01-01", "New Year's Day"}, {"2026-02-17", "Lunar New Year"}, {"2026-02-18", "Lunar New Year"}, {"2026-02-19", "Lunar New Year"},
                {"2026-04-03", "Good Friday"}, {"2026-04-06", "Easter Monday"}, {"2026-04-07", "Ching Ming Festival"}, {"2026-05-01", "Labour Day"},
                {"2026-05-25", "Buddha's Birthday"}, {"2026-06-19", "Tuen Ng Festival"}, {"2026-07-01", "HKSAR Establishment Day"},
                {"2026-09-26", "Day after Mid-Autumn Festival"}, {"2026-10-01", "National Day"}, {"2026-10-19", "Day after Chung Yeung Festival"},
                {"2026-12-25", "Christmas"}, {"2026-12-28", "First weekday after Christmas"},
                {"2027-01-01", "New Year's Day"}, {"2027-02-08", "Lunar New Year"}, {"2027-02-09", "Lunar New Year"},
                {"2027-03-26", "Good Friday"}, {"2027-03-29", "Easter Monday"}, {"2027-04-05", "Ching Ming Festival"}, {"2027-05-13", "Buddha's Birthday"},
                {"2027-06-09", "Tuen Ng Festival"}, {"2027-07-01", "HKSAR Establishment Day"}, {"2027-10-01", "National Day"},
                {"2027-10-08", "Chung Yeung Festival"}, {"2027-12-27", "First weekday after Christmas"}})
            t("HK", d[0], d[1]);
        est("HK", "2027-09-16", "Day after Mid-Autumn Festival");
        t("HK", "2026-12-24", "Christmas Eve", "12:00", false);
        t("HK", "2026-12-31", "New Year's Eve", "12:00", false);
        t("HK", "2027-02-05", "Lunar New Year's Eve", "12:00", false);
        t("HK", "2027-12-24", "Christmas Eve", "12:00", false);
        t("HK", "2027-12-31", "New Year's Eve", "12:00", false);

        // Mainland China (Shanghai / Shenzhen): closed on the State Council holidays, weekdays only.
        for (String[] d : new String[][]{
                {"2026-01-01", "New Year's Day"}, {"2026-01-02", "New Year's Day"}, {"2026-02-16", "Spring Festival"}, {"2026-02-17", "Spring Festival"},
                {"2026-02-18", "Spring Festival"}, {"2026-02-19", "Spring Festival"}, {"2026-02-20", "Spring Festival"}, {"2026-02-23", "Spring Festival"},
                {"2026-04-06", "Qingming Festival"}, {"2026-05-01", "Labour Day"}, {"2026-05-04", "Labour Day"}, {"2026-05-05", "Labour Day"},
                {"2026-06-19", "Dragon Boat Festival"}, {"2026-09-25", "Mid-Autumn Festival"}, {"2026-10-01", "National Day"}, {"2026-10-02", "National Day"},
                {"2026-10-05", "National Day"}, {"2026-10-06", "National Day"}, {"2026-10-07", "National Day"}})
            t("CN", d[0], d[1]);
        for (String[] d : new String[][]{
                {"2027-01-01", "New Year's Day"}, {"2027-02-05", "Spring Festival"}, {"2027-02-08", "Spring Festival"}, {"2027-02-09", "Spring Festival"},
                {"2027-02-10", "Spring Festival"}, {"2027-02-11", "Spring Festival"}, {"2027-02-12", "Spring Festival"}, {"2027-04-05", "Qingming Festival"},
                {"2027-05-03", "Labour Day"}, {"2027-05-04", "Labour Day"}, {"2027-05-05", "Labour Day"}, {"2027-06-09", "Dragon Boat Festival"},
                {"2027-09-15", "Mid-Autumn Festival"}, {"2027-10-01", "National Day"}, {"2027-10-04", "National Day"}, {"2027-10-05", "National Day"},
                {"2027-10-06", "National Day"}, {"2027-10-07", "National Day"}})
            est("CN", d[0], d[1]);

        // South Korea (KRX). The last trading day of the year is a market holiday.
        for (String[] d : new String[][]{
                {"2026-01-01", "New Year's Day"}, {"2026-02-16", "Seollal"}, {"2026-02-17", "Seollal"}, {"2026-02-18", "Seollal"},
                {"2026-03-02", "Independence Movement Day (substitute)"}, {"2026-05-01", "Labour Day"}, {"2026-05-05", "Children's Day"},
                {"2026-05-25", "Buddha's Birthday (substitute)"}, {"2026-06-03", "Local elections"}, {"2026-07-17", "Constitution Day"},
                {"2026-08-17", "Liberation Day (substitute)"}, {"2026-09-24", "Chuseok"}, {"2026-09-25", "Chuseok"}, {"2026-10-05", "National Foundation Day (substitute)"},
                {"2026-10-09", "Hangul Day"}, {"2026-12-25", "Christmas"}, {"2026-12-31", "Year-end market holiday"}})
            t("KR", d[0], d[1]);
        for (String[] d : new String[][]{
                {"2027-01-01", "New Year's Day"}, {"2027-02-08", "Seollal"}, {"2027-02-09", "Seollal (substitute)"}, {"2027-03-01", "Independence Movement Day"},
                {"2027-05-05", "Children's Day"}, {"2027-05-13", "Buddha's Birthday"}, {"2027-08-16", "Liberation Day (substitute)"},
                {"2027-09-14", "Chuseok"}, {"2027-09-15", "Chuseok"}, {"2027-09-16", "Chuseok"}, {"2027-10-04", "National Foundation Day (substitute)"},
                {"2027-10-11", "Hangul Day (substitute)"}, {"2027-12-27", "Christmas (substitute)"}, {"2027-12-31", "Year-end market holiday"}})
            est("KR", d[0], d[1]);

        // Taiwan (TWSE).
        for (String[] d : new String[][]{
                {"2026-01-01", "New Year's Day"}, {"2026-02-12", "Lunar New Year"}, {"2026-02-13", "Lunar New Year"}, {"2026-02-16", "Lunar New Year"},
                {"2026-02-17", "Lunar New Year"}, {"2026-02-18", "Lunar New Year"}, {"2026-02-19", "Lunar New Year"}, {"2026-02-20", "Lunar New Year"},
                {"2026-02-27", "Peace Memorial Day"}, {"2026-04-03", "Children's Day"}, {"2026-04-06", "Tomb Sweeping Day"}, {"2026-05-01", "Labour Day"},
                {"2026-06-19", "Dragon Boat Festival"}, {"2026-09-25", "Mid-Autumn Festival"}, {"2026-09-28", "Teachers' Day"},
                {"2026-10-09", "National Day"}, {"2026-10-26", "Taiwan Restoration Day"}, {"2026-12-25", "Constitution Day"}})
            t("TW", d[0], d[1]);
        for (String[] d : new String[][]{
                {"2027-01-01", "New Year's Day"}, {"2027-02-04", "Lunar New Year"}, {"2027-02-05", "Lunar New Year"}, {"2027-02-08", "Lunar New Year"},
                {"2027-02-09", "Lunar New Year"}, {"2027-02-10", "Lunar New Year"}, {"2027-03-01", "Peace Memorial Day (substitute)"},
                {"2027-04-05", "Tomb Sweeping Day"}, {"2027-04-06", "Children's Day (substitute)"}, {"2027-06-09", "Dragon Boat Festival"},
                {"2027-09-15", "Mid-Autumn Festival"}, {"2027-09-28", "Teachers' Day"}, {"2027-10-11", "National Day (substitute)"},
                {"2027-10-25", "Taiwan Restoration Day"}, {"2027-12-24", "Constitution Day (substitute)"}})
            est("TW", d[0], d[1]);

        // India (NSE / BSE). The 2027 list is published each December - these are estimates until then.
        for (String[] d : new String[][]{
                {"2026-01-26", "Republic Day"}, {"2026-03-03", "Holi"}, {"2026-03-26", "Shri Ram Navami"}, {"2026-03-31", "Shri Mahavir Jayanti"},
                {"2026-04-03", "Good Friday"}, {"2026-04-14", "Dr. Ambedkar Jayanti"}, {"2026-05-01", "Maharashtra Day"}, {"2026-05-28", "Bakri Id"},
                {"2026-06-26", "Muharram"}, {"2026-09-14", "Ganesh Chaturthi"}, {"2026-10-02", "Gandhi Jayanti"}, {"2026-10-20", "Dussehra"},
                {"2026-11-10", "Diwali Balipratipada"}, {"2026-11-24", "Guru Nanak Jayanti"}, {"2026-12-25", "Christmas"}})
            t("IN", d[0], d[1]);
        for (String[] d : new String[][]{
                {"2027-01-26", "Republic Day"}, {"2027-03-22", "Holi"}, {"2027-03-26", "Good Friday"}, {"2027-04-14", "Dr. Ambedkar Jayanti"},
                {"2027-10-29", "Diwali"}})
            est("IN", d[0], d[1]);
    }
}
