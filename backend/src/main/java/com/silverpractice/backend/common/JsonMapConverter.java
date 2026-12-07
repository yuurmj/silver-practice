package com.silverpractice.backend.common;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Map(단계 ID → 값)을 DB의 문자열 칸 하나에 JSON으로 저장한다.
 * 값은 선택 단계면 문자열(선택지 id), 수량 단계면 정수다.
 */
@Converter
public class JsonMapConverter implements AttributeConverter<Map<String, Object>, String> {

	private static final JsonMapper MAPPER = JsonMapper.builder().build();
	private static final TypeReference<LinkedHashMap<String, Object>> TYPE = new TypeReference<>() {
	};

	@Override
	public String convertToDatabaseColumn(Map<String, Object> attribute) {
		return attribute == null ? null : MAPPER.writeValueAsString(attribute);
	}

	@Override
	public Map<String, Object> convertToEntityAttribute(String dbData) {
		return dbData == null ? null : MAPPER.readValue(dbData, TYPE);
	}
}
