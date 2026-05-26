package com.example.otp.model;

public class OtpConfig {

    private Long id;
    private int codeLength;
    private int ttlSeconds;

    public OtpConfig() {
    }

    public OtpConfig(Long id, int codeLength, int ttlSeconds) {
        this.id = id;
        this.codeLength = codeLength;
        this.ttlSeconds = ttlSeconds;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public int getCodeLength() { return codeLength; }
    public void setCodeLength(int codeLength) { this.codeLength = codeLength; }

    public int getTtlSeconds() { return ttlSeconds; }
    public void setTtlSeconds(int ttlSeconds) { this.ttlSeconds = ttlSeconds; }
}
