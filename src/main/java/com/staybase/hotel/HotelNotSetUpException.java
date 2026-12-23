package com.staybase.hotel;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Prices need the hotel's currency and tax rate. */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class HotelNotSetUpException extends RuntimeException {}
