package com.example.nurselink;

public class SensorData {
    public float ambientTemp;
    public float bodyTemp;
    public float heartRate;
    public float spo2;
    public float accelX, accelY, accelZ;
    public String motionState;
    public long timestamp;

    public SensorData() {
        motionState = "Still";
        timestamp = System.currentTimeMillis();
    }

    // Parses: "AMB:24.1,OBJ:36.6,HR:88,SPO2:98,AX:0.12,AY:-0.04,AZ:9.79"
    public static SensorData parse(String raw) {
        SensorData d = new SensorData();
        try {
            String[] parts = raw.trim().split(",");
            for (String part : parts) {
                String[] kv = part.split(":");
                if (kv.length != 2) continue;
                float val = Float.parseFloat(kv[1].trim());
                switch (kv[0].trim()) {
                    case "AMB":  d.ambientTemp = val; break;
                    case "OBJ":  d.bodyTemp    = val; break;
                    case "HR":   d.heartRate   = val; break;
                    case "SPO2": d.spo2        = val; break;
                    case "AX":   d.accelX      = val; break;
                    case "AY":   d.accelY      = val; break;
                    case "AZ":   d.accelZ      = val; break;
                }
            }
            double mag = Math.sqrt(
                    d.accelX * d.accelX +
                            d.accelY * d.accelY +
                            d.accelZ * d.accelZ);
            if (Math.abs(mag - 9.8) > 3.0)      d.motionState = "Fall detected!";
            else if (Math.abs(mag - 9.8) > 1.0) d.motionState = "Moving";
            else                                  d.motionState = "Still";
        } catch (Exception e) {
            return null;
        }
        return d;
    }
}