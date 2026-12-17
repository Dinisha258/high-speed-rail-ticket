package com.hsr.ticket.domain;

import lombok.Data;

@Data
public class Station {
    private Long id;
    private String code;
    private String name;
    private String city;
    private String pinyin;
}