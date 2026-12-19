package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Optional;

import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_OPERATOR_DESCENDANT_LEAF;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_OPERATOR_DESCENDANT_OF;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_OPERATOR_IS_A;

/**
 * The hierarchy semantics of a branch entry: which terms of the subtree below the base term it admits.
 *
 * <ul>
 *   <li>{@link #IS_A} admits the base term and every term below it. A branch that states no operator means this.</li>
 *   <li>{@link #DESCENDANT_OF} admits every term below the base term, but not the base term itself.</li>
 *   <li>{@link #DESCENDANT_LEAF} admits only the terms below the base term that have no children.</li>
 * </ul>
 *
 * The wire forms spell each operator with its {@link #getText() token}, and no other spelling is read.
 */
public enum BranchOperator
{
  IS_A(VALUE_CONSTRAINTS_OPERATOR_IS_A),
  DESCENDANT_OF(VALUE_CONSTRAINTS_OPERATOR_DESCENDANT_OF),
  DESCENDANT_LEAF(VALUE_CONSTRAINTS_OPERATOR_DESCENDANT_LEAF);

  private final String text;

  BranchOperator(String text)
  {
    this.text = text;
  }

  /** The operator's wire token, such as {@code descendant-of}. */
  @JsonValue
  public String getText()
  {
    return text;
  }

  /** The operator the token spells exactly, or empty for any other string. */
  public static Optional<BranchOperator> fromText(String text)
  {
    for (BranchOperator operator : values())
      if (operator.text.equals(text))
        return Optional.of(operator);
    return Optional.empty();
  }

  @Override
  public String toString()
  {
    return text;
  }
}
