package com.aec.amazon.api;

import com.aecob.common.result.Result;
import com.aec.quote.api.QuoteClientOneFeign;
import com.aec.quote.api.dto.QuoteDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;


@Component
public class QuoteClientOneFeignManager {
	@Autowired
	QuoteClientOneFeign quoteClientOneFeign;
	public Boolean saveAction(QuoteDTO dto){
		return Result.isSuccess(quoteClientOneFeign.saveAction(dto));
	}


}