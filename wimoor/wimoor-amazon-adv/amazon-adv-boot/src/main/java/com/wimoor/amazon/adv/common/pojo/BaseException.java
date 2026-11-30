package com.wimoor.amazon.adv.common.pojo;

import com.wimoor.common.mvc.BizException;

public class BaseException extends BizException{
	public BaseException(String message) {
		super(message);
		// TODO Auto-generated constructor stub
	}
	public BaseException(String message,String code) {
		super(message);
		this.Code=code;
		// TODO Auto-generated constructor stub
	}
	/**
		 * 
		 */
	private static final long serialVersionUID = 1L;
	public String Code;
    public static String AmazonBusy="amzbusy";
    public static String SystemBusy="sysbusy";
	public static String Expired="expired";
	public void setCode(String string) {
		// TODO Auto-generated method stub
		this.Code=string;
	}
	
	public String getCode() {
		return Code;
	}

	/* ===== 生产级重试/鉴权分类所需字段（不改原有构造与调用链） ===== */

	/** 亚马逊返回的 HTTP 状态码，例如 401/429/5xx */
	private Integer httpStatus;

	/** 429 响应头 Retry-After（秒） */
	private Integer retryAfterSeconds;

	public Integer getHttpStatus() {
		return httpStatus;
	}

	public void setHttpStatus(Integer httpStatus) {
		this.httpStatus = httpStatus;
	}

	public Integer getRetryAfterSeconds() {
		return retryAfterSeconds;
	}

	public void setRetryAfterSeconds(Integer retryAfterSeconds) {
		this.retryAfterSeconds = retryAfterSeconds;
	}

	/** 是否值得重试：429、5xx 或已标记亚马逊繁忙 */
	public boolean isRetryable() {
		if (httpStatus != null && (httpStatus == 429 || httpStatus >= 500)) {
			return true;
		}
		return AmazonBusy.equals(this.Code);
	}

	/** 是否鉴权失效：401 或明确的 Unauthorized 报文 */
	public boolean isUnauthorized() {
		if (httpStatus != null && httpStatus == 401) {
			return true;
		}
		String msg = getMessage();
		if (msg != null && (msg.contains("Unauthorized")
				|| msg.contains("Not authorized to access scope")
				|| msg.contains("The access token expired")
				|| msg.contains("access token expired"))) {
			return true;
		}
		return false;
	}
}
