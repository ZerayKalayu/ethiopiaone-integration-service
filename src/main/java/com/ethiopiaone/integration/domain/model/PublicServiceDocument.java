package com.ethiopiaone.integration.domain.model;

import lombok.*;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicServiceDocument {

    private UUID id;
    private UUID serviceTypeId;
    private String documentName;
    private String documentCode;
    private boolean mandatory;
    private int maxCount;
}
