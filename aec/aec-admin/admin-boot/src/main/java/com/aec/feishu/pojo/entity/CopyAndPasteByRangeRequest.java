package com.aec.feishu.pojo.entity;

import lombok.Data;

@Data
public class CopyAndPasteByRangeRequest {
    String spreadsheetToken;
    String sheetName;
    String srcRange;
}
