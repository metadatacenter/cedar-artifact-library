package org.metadatacenter.artifacts.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.fields.NumericDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;
import org.metadatacenter.model.validation.NumericPolicy;
import static org.junit.jupiter.api.Assertions.*;

class ExactNumericPreservationTest {
  @Test void defaultsAndBoundsSurviveBothModelPathsWithoutRounding() {
    for (String text : new String[] {"9007199254740993", "9223372036854775808",
        "0.10000000000000001", "1.0000000000000001", "1e9999"}) {
      Number exact = NumericPolicy.number(text);
      var original = NumericField.builder().withName("Exact")
          .withNumericType(XsdNumericDatatype.DECIMAL).withDefaultValue(exact)
          .withMinValue(exact).withMaxValue(exact).build();
      var json = new JsonArtifactRenderer().renderFieldSchemaArtifact(original);
      var yaml = new YamlArtifactRenderer(false).renderFieldSchemaArtifact(original);
      var fromJson = new JsonArtifactReader().readFieldSchemaArtifact(json);
      var fromYaml = new YamlArtifactReader().readFieldSchemaArtifact(yaml);
      for (var result : new org.metadatacenter.artifacts.model.core.FieldSchemaArtifact[] {fromJson, fromYaml}) {
        var constraints = result.valueConstraints().orElseThrow().asNumericValueConstraints();
        assertEquals(0, NumericPolicy.compare(text, constraints.defaultValue().orElseThrow().value().toString()));
        assertEquals(0, NumericPolicy.compare(text, constraints.minValue().orElseThrow().toString()));
        assertEquals(0, NumericPolicy.compare(text, constraints.maxValue().orElseThrow().toString()));
      }
    }
  }

  @Test void floatingPointYamlPreservesDecimalValuesAtIntegerBoundaries() throws Exception {
    for (Number value : new Number[] {2147483648f, Math.nextDown(2147483648f), Math.nextUp(2147483648f),
        -2147483648f, Float.MAX_VALUE, Float.MIN_VALUE, 0f, 2147483648d, Double.MAX_VALUE, Double.MIN_VALUE}) {
      var original = NumericField.builder().withName("Boundary")
          .withNumericType(XsdNumericDatatype.DECIMAL).withDefaultValue(value)
          .withMinValue(value).withMaxValue(value).build();
      for (boolean fullQuotes : new boolean[] {false, true}) {
        String source = org.metadatacenter.artifacts.model.tools.YamlSerializer.getYAML(original, false, fullQuotes);
        var parsed = org.metadatacenter.artifacts.model.reader.ArtifactSourceParser.yaml(source);
        var read = new YamlArtifactReader().readFieldSchemaArtifact(parsed).valueConstraints()
            .orElseThrow().asNumericValueConstraints();
        assertEquals(0, NumericPolicy.compare(value.toString(), read.defaultValue().orElseThrow().value().toString()));
        assertEquals(0, NumericPolicy.compare(value.toString(), read.minValue().orElseThrow().toString()));
        assertEquals(0, NumericPolicy.compare(value.toString(), read.maxValue().orElseThrow().toString()));
      }
    }
  }

  /** A bound stored as 1E+1 is served as 10, and the text is what the TypeScript library writes. */
  @ParameterizedTest
  @CsvSource({"1E+1,10", "1.5E+2,150", "10.0,10", "1.10,1.1", "1.5E-7,0.00000015", "0.0,0", "-2.50,-2.5",
    "1e21,1000000000000000000000", "1E+1000,1E+1000"})
  void writesOnePlainSpellingOfANumber(String stated, String written) {
    Number number = NumericPolicy.number(stated);
    var field = NumericField.builder().withName("Plain").withNumericType(XsdNumericDatatype.DECIMAL)
        .withDefaultValue(number).withMinValue(number).withMaxValue(number).build();
    String yaml = YamlSerializer.getYAML(field, false, true);
    for (String key : new String[] {"default", "minValue", "maxValue"})
      assertTrue(yaml.contains("\n" + key + ": " + written + "\n"), yaml);
    var constraints = new JsonArtifactRenderer().renderFieldSchemaArtifact(field).get("_valueConstraints");
    assertEquals(written, constraints.get("defaultValue").asText());
    if (!written.contains("."))
      assertEquals(written, constraints.get("minValue").toString());
    assertEquals(new NumericDefaultValue(NumericPolicy.number(written)), new NumericDefaultValue(number));
  }

  @Test void rejectsNonFiniteDefaults() {
    assertThrows(NumberFormatException.class, () -> NumericField.builder().withName("Bad")
        .withNumericType(XsdNumericDatatype.DECIMAL).withDefaultValue(Double.NaN).build());
  }
}
