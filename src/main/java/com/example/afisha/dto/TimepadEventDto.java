package com.example.afisha.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;


@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class TimepadEventDto {

    private Long id;

    private String name;

    @JsonProperty("description_short")
    private String descriptionShort;

    @JsonProperty("starts_at")
    private String startsAt;

    private Location location;

    @JsonProperty("registration_data")
    private RegistrationData registrationData;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public class Location {

        private String city;

        private String address;

    }


    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public class RegistrationData {

        @JsonProperty("price_min")
        private BigDecimal priceMin;

    }



}
