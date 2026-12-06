package com.example.nurselink;

import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class Patient {

    private String id;
    private String name;
    private long   age;
    private String gender;
    private String roomBed;
    private String condition;
    private String deviceId;

    public Patient() {}

    @Exclude
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public long getAge() { return age; }
    public void setAge(long age) { this.age = age; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getRoomBed() { return roomBed; }
    public void setRoomBed(String roomBed) { this.roomBed = roomBed; }

    public String getCondition() { return condition; }
    public void setCondition(String condition) { this.condition = condition; }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
}