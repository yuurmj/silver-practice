package com.silverpractice.backend.common;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** 문자열 목록(예: 세션의 단계 순서)을 DB의 문자열 칸 하나에 JSON 배열로 저장한다. */
@Converter
public class JsonListConverter implements AttributeConverter<List<String>, String> {

	private static final JsonMapper MAPPER = JsonMapper.builder().build();
	private static final TypeReference<ArrayList<String>> TYPE = new TypeReference<>() {
	};

	@Override
	public String convertToDatabaseColumn(List<String> attribute) {
		return attribute == null ? null : MAPPER.writeValueAsString(attribute);
	}

	@Override
	public List<String> convertToEntityAttribute(String dbData) {
		return dbData == null ? null : MAPPER.readValue(dbData, TYPE);
	}
}
