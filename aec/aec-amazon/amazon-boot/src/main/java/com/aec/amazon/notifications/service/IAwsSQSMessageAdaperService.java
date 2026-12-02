package com.aec.amazon.notifications.service;


public interface IAwsSQSMessageAdaperService {
	boolean handlerMessage(String body);
}
