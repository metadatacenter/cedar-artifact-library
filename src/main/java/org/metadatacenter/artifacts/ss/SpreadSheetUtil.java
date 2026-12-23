package org.metadatacenter.artifacts.ss;

import org.apache.commons.text.WordUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Drawing;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;

import java.math.BigDecimal;

public class SpreadSheetUtil
{
  static public void checkColumnSpecification(String columnSpecification)
  {
    if (columnSpecification.isEmpty())
      throw new RuntimeException("empty column specification");

    if (!columnSpecification.equals("+")) {
      for (int i = 0; i < columnSpecification.length(); i++) {
        char c = columnSpecification.charAt(i);
        if (!isAlpha(c))
          throw new RuntimeException("invalid column specification " + columnSpecification);
      }
    }
  }

  static public void checkRowSpecification(String rowSpecification)
  {
    if (rowSpecification.isEmpty())
      throw new RuntimeException("empty row specification");

    if (!rowSpecification.equals("*")) {
      for (int i = 0; i < rowSpecification.length(); i++) {
        char c = rowSpecification.charAt(i);
        if (!isNumeric(c))
          throw new RuntimeException("invalid row specification " + rowSpecification);
      }
    }
  }

  /**
   * @param columnName alphabetic spreadsheet column name (e.g. {@code "A"})
   * @return 1-based column number
   */
  static public int columnName2Index(String columnName)
  {
    int pos = 0;

    checkColumnSpecification(columnName);

    for (int i = 0; i < columnName.length(); i++) {
      pos *= 26;
      try {
        pos += Integer.parseInt(columnName.substring(i, i + 1), 36) - 9;
      } catch (NumberFormatException e) {
        throw new RuntimeException("invalid column name " + columnName);
      }
    }
    return pos;
  }

  /**
   * @param columnNumber 1-based column number
   * @return alphabetic spreadsheet column name (e.g. {@code "A"})
   */
  static public String columnNumber2Name(int columnNumber)
  {
    String col = "";
    while (columnNumber > 0) {
      columnNumber--;
      col = (char)(columnNumber % 26 + 65) + col;
      columnNumber = columnNumber / 26;
    }
    return col;
  }

  /**
   * @param row 1-based row specification
   * @return 1-based row number
   */
  static public int row2Number(String row)
  {
    if (row.isEmpty())
      throw new RuntimeException("empty row number");

    try {
      return Integer.parseInt(row);
    } catch (NumberFormatException e) {
      throw new RuntimeException(row + " is not a valid row number");
    }
  }

  /**
   * @param sheet the spreadsheet sheet
   * @param columnSpecification alphabetic column specification (e.g. {@code "A"})
   * @return 1-based column number
   */
  public static int getColumnNumber(Sheet sheet, String columnSpecification)
  {
    checkColumnSpecification(columnSpecification);
    return columnName2Index(columnSpecification);
  }

  /**
   * @param sheet the spreadsheet sheet
   * @param rowSpecification numeric row specification (e.g. {@code "1"})
   * @return 1-based row number
   */
  public static int getRowNumber(Sheet sheet, String rowSpecification)
  {
    checkRowSpecification(rowSpecification);
    return Integer.parseInt(rowSpecification);
  }

  public static Sheet getSheet(Workbook workbook, String sheetName)
  {
    Sheet sheet = workbook.getSheet(sheetName);

    if (sheet == null)
      throw new RuntimeException("invalid sheet name " + sheetName);

    return sheet;
  }

  public static void setCellComment(Cell cell, String commentText)
  {
    Drawing drawingPatriarch = cell.getSheet().createDrawingPatriarch();
    CreationHelper creationHelper = cell.getSheet().getWorkbook().getCreationHelper();
    ClientAnchor clientAnchor = creationHelper.createClientAnchor();
    String wrappedText = WordUtils.wrap(commentText == null ? "" : commentText, 80);
    int numberOfNewLines = (int)wrappedText.chars().filter(ch -> ch == '\n').count();

    clientAnchor.setCol1(cell.getColumnIndex());
    clientAnchor.setRow1(cell.getRowIndex());
    clientAnchor.setCol2(cell.getColumnIndex() + 3); // TODO Not principled but should work for the moment
    clientAnchor.setRow2(cell.getRowIndex() + numberOfNewLines + 1);

    Comment newComment = drawingPatriarch.createCellComment(clientAnchor);
    newComment.setString(creationHelper.createRichTextString(wrappedText));
    newComment.setAuthor("CEDAR Metadata Validator");
    cell.setCellComment(newComment);
  }

  public static StringBuffer convertSheetToTsv(Sheet sheet)
  {
    return convertSheetToFlatFile(sheet, "\t");
  }

  public static StringBuffer convertSheetToCsv(Sheet sheet)
  {
    return convertSheetToFlatFile(sheet, ",");
  }

  public static StringBuffer convertSheetToFlatFile(Sheet sheet, String separator)
  {
    StringBuffer data = new StringBuffer();
    Row firstRow = sheet.getRow(0);
    if (firstRow == null) {
      return data;
    }
    int rowCount = sheet.getLastRowNum();
    int colCount = Math.max(0, (int) firstRow.getLastCellNum());

    for (int i = 0; i <= rowCount; i++) {
      Row row = sheet.getRow(i);
      if (row == null) {
        data.append(System.lineSeparator());
        continue;
      }
      boolean firstVisibleColumn = true;
      for (int j = 0; j < colCount; j++) {
        if (!sheet.isColumnHidden(j)) {
          Cell cell = row.getCell(j, Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
          String cellValue = "";

          switch (cell.getCellType()) {
          case STRING:
            cellValue = cell.getStringCellValue();
            break;
          case NUMERIC:
            // Plain decimal text with no trailing zeros, so 3 is "3" and 3.50 is "3.5". A whole number
            // never shows a decimal point.
            cellValue = BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            break;
          case BOOLEAN:
            cellValue = String.valueOf(cell.getBooleanCellValue());
            break;
          case FORMULA:
            cellValue = cell.getCellFormula();
            break;
          default:
            break;
          }

          if (!firstVisibleColumn) {
            data.append(separator);
          }

          data.append(cellValue);
          firstVisibleColumn = false;
        }
      }
      data.append(System.lineSeparator());
    }

    return data;
  }

  private static boolean isAlpha(char c) {return c >= 'A' && c <= 'Z';}

  private static boolean isNumeric(char c) {return c >= '0' && c <= '9';}

}
