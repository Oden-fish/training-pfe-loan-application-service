package com.example.loan.application.hello;

/** Kafka に送ったイベント。{@code id} は CloudEvents の ID、{@code type} は CloudEvents の種類。 */
public record HelloEvent(String id, String type, String message) {}
