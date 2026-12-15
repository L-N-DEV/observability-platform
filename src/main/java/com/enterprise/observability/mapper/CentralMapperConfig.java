package com.enterprise.observability.mapper;

import org.mapstruct.InjectionStrategy;
import org.mapstruct.MapperConfig;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * Shared MapStruct settings for every mapper in the service.
 *
 * <ul>
 *   <li>Mappers are Spring beans with constructor injection.
 *   <li>A target property left unmapped fails the build, so a field added to a DTO or entity can't
 *       be silently dropped.
 * </ul>
 */
@MapperConfig(
    componentModel = MappingConstants.ComponentModel.SPRING,
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CentralMapperConfig {}
