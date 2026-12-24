package com.athleteos.config;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/** Stable, fictional fixtures. Values are illustrative training benchmarks, not real records. */
final class DemoSportCatalog {
    record Metric(String name, String unit, BigDecimal base, BigDecimal step, boolean lower) {
        BigDecimal reading(int athlete, int sample) {
            // Athlete 0 is strongest; all athletes gradually improve.
            return base.add(step.multiply(BigDecimal.valueOf((2 - athlete) * 2L + sample)));
        }
    }
    record Spec(String sport, String specialization, String event, List<String> drills,
                List<Metric> metrics) {
        String slug() { return sport.toLowerCase(Locale.ROOT).replace(' ', '-'); }
    }
    private static Metric m(String name, String unit, String base, String step) {
        BigDecimal change = new BigDecimal(step);
        return new Metric(name, unit, new BigDecimal(base), change, change.signum() < 0);
    }
    private static Spec s(String sport, String focus, String event, String drills, Metric... metrics) {
        return new Spec(sport, focus, event, List.of(drills.split(";")), List.of(metrics));
    }
    static final List<Spec> SPORTS = List.of(
        s("Athletics", "Sprint mechanics and jumps", "100m Sprint Meet",
            "Starting block technique;Acceleration intervals;Flying 30m sprints;Stride mechanics;Long jump approach;Speed endurance;Race rehearsal;Recovery mobility",
            m("100m Sprint","sec","13.20","-0.12"), m("Standing Long Jump","cm","180","4"), m("30m Sprint Time","sec","4.90","-0.06")),
        s("Badminton", "Footwork and shot placement", "Shuttle Skills Challenge",
            "Split-step footwork;Clear and drop drills;Net shots;Smash placement;Multi-shuttle intervals;Defensive retrieval;Match rehearsal;Mobility",
            m("Smash Accuracy","%","58","3"), m("Shuttle Footwork Time","sec","21.0","-0.4"), m("Serve Accuracy","%","63","2")),
        s("Basketball", "Shooting and court movement", "Free Throw Challenge",
            "Form shooting;Ball handling;Free throw routine;Defensive slides;Pick and roll drills;Rebounding;Scrimmage;Recovery mobility",
            m("Free Throw Accuracy","%","60","3"), m("Three Point Accuracy","%","25","2"), m("Vertical Jump","cm","40","2")),
        s("Cricket", "Batting and fielding", "Batting Skills Challenge",
            "Front-foot drives;Back-foot technique;Throwing accuracy;Net batting;Catching drills;Running between wickets;Match scenario nets;Recovery mobility",
            m("Batting Strike Rate","runs/100 balls","88","4"), m("Bowling Economy","runs/over","8.8","-0.25"), m("Catch Success Rate","%","65","2")),
        s("Cycling", "Endurance and time trials", "10km Time Trial",
            "Cadence technique;Aerobic ride;Threshold intervals;Hill repeats;Cornering drills;Tempo ride;Time trial rehearsal;Easy recovery ride",
            m("10km Cycling Time","sec","1200","-18"), m("Average Power","W","145","5"), m("20min Cycling Distance","km","8.0","0.25")),
        s("Football", "Passing and defensive transitions", "Passing Skills Challenge",
            "First touch;Short passing;Defensive positioning;Dribbling cones;Transition drills;Small-sided game;Set-piece rehearsal;Recovery mobility",
            m("Passing Accuracy","%","62","3"), m("20m Sprint Time","sec","3.80","-0.05"), m("Shot Accuracy","%","45","3")),
        s("General Fitness", "Strength and aerobic conditioning", "Push-up Challenge",
            "Movement screening;Full-body strength;Aerobic intervals;Core control;Functional circuit;Mobility flow;Fitness benchmark;Active recovery",
            m("Push-ups in 60 Seconds","reps","18","2"), m("Core Plank Hold","sec","60","8"), m("5km Endurance Pace","min/km","6.6","-0.12")),
        s("Karate", "Kata precision and Kumite timing", "Kata Skills Challenge",
            "Kata foundations;Kumite footwork;Hip mobility;Reaction drills;Kata sequencing;Technical rehearsal;Sparring conditioning;Recovery mobility",
            m("Kata Technical Score","pts","6.8","0.24"), m("Kumite Reaction Time","ms","280","-7"), m("Agility T-Test","sec","11.7","-0.18")),
        s("Swimming", "Freestyle technique and turns", "100m Freestyle Meet",
            "Streamline drills;Freestyle technique;Kick sets;Flip turns;Aerobic laps;Sprint intervals;Race pace sets;Easy recovery swim",
            m("100m Freestyle Time","sec","78","-1.8"), m("50m Freestyle Time","sec","36","-0.8"), m("400m Freestyle Time","sec","370","-6")),
        s("Tennis", "Serve and baseline consistency", "First Serve Challenge",
            "Forehand placement;Backhand drills;First serve routine;Return practice;Volley technique;Baseline rallies;Practice sets;Mobility",
            m("First Serve Accuracy","%","54","3"), m("Serve Speed","km/h","115","3"), m("Unforced Errors per Set","errors","14","-1")),
        s("Volleyball", "Serving, setting and blocking", "Serve Skills Challenge",
            "Overhand serves;Passing platform;Setting drills;Block footwork;Approach jumps;Defensive coverage;Scrimmage;Recovery mobility",
            m("Serve Accuracy","%","60","3"), m("Attack Success Rate","%","35","3"), m("Approach Jump","cm","42","2")),
        s("Weightlifting", "Olympic lifting technique", "Snatch Skills Meet",
            "Empty bar technique;Snatch pulls;Clean technique;Front squats;Overhead stability;Clean and jerk;Competition rehearsal;Mobility",
            m("Snatch","kg","40","2.5"), m("Clean and Jerk","kg","55","2.5"), m("Front Squat","kg","70","2.5"))
    );

    private DemoSportCatalog() {}
}
