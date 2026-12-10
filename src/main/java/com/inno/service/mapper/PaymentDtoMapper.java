package com.inno.service.mapper;

import com.inno.repository.model.Payment;
import com.inno.service.dto.PaymentDtoRequest;
import com.inno.service.dto.PaymentDtoResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PaymentDtoMapper {
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "timestamp", ignore = true)
    Payment dtoToModel(PaymentDtoRequest dtoRequest);

    PaymentDtoResponse modelToDto(Payment model);
}
