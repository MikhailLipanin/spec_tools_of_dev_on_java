package com.example.otp.model.dto;

public class GenerateOtpRequest {

    private String operationId;
    private String channel;
    private String destination;

    public String getOperationId() { return operationId; }
    public void setOperationId(String operationId) { this.operationId = operationId; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
}
