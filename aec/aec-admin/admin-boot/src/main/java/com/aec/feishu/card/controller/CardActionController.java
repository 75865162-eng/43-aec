package com.aec.feishu.card.controller;
import com.lark.oapi.Client;
import com.lark.oapi.card.CardActionHandler;
import com.lark.oapi.card.model.CardAction;

import com.lark.oapi.core.request.RequestOptions;
import com.lark.oapi.core.utils.Jsons;
import com.lark.oapi.sdk.servlet.ext.ServletAdapter;
import com.lark.oapi.service.im.v1.enums.ReceiveIdTypeEnum;
import com.lark.oapi.service.im.v1.model.CreateMessageReq;
import com.lark.oapi.service.im.v1.model.CreateMessageReqBody;
import com.aec.feishu.config.FeiShuClientBuilder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CardActionController {
	
@Autowired
FeiShuClientBuilder feiBuilder;
  //1. 注册卡片处理器
 

  // 2. 注入 ServletAdapter 示例
  @Autowired
  private ServletAdapter servletAdapter;

  //3. 注册服务路由
  @RequestMapping("/webhook/card/{appid}")
  public void card(@PathVariable String appid,HttpServletRequest request, HttpServletResponse response)
      throws Throwable {
    //3.1 回调扩展包卡片行为处理回调
	    CardActionHandler CARD_ACTION_HANDLER = CardActionHandler.newBuilder("v", "e",
		      new CardActionHandler.ICardHandler() {
		        @Override
		        public Object handle(CardAction cardAction) {
		          // 1.1 处理卡片行为
		          System.out.println(Jsons.DEFAULT.toJson(cardAction));
		          System.out.println(cardAction.getRequestId());

		          // 1.2 获取租户 key
		          String tenantKey = cardAction.getTenantKey();
		          // 发送请求
		          Client client=feiBuilder.getClient(appid);
		          try {
					client.im().message().create(CreateMessageReq.newBuilder()
					          .receiveIdType(ReceiveIdTypeEnum.OPEN_ID.getValue())
					          .createMessageReqBody(CreateMessageReqBody.newBuilder()
					              .content("text")
					              .build())
					          .build()
					      , RequestOptions.newBuilder()
					          .tenantKey(tenantKey)
					          .build());
				} catch (Exception e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				}

		          return null;
		        }
		      }).build();
    // 飞书 oapi-sdk-servlet-ext 1.0.0-rc3 的方法签名基于 javax.servlet，
    // Boot3/jakarta 下编译期类型不匹配；改用反射按方法名调用，规避编译错误。
    // 运行时风险：SDK 内部会将参数强转为 javax.servlet.HttpServletRequest，
    // 需测试环境验证飞书回调是否可用（如不可用需升级 SDK 或自实现回调解析）。
    try {
      java.lang.reflect.Method m = servletAdapter.getClass().getMethod(
          "handleCardAction", Class.forName("javax.servlet.http.HttpServletRequest"),
          Class.forName("javax.servlet.http.HttpServletResponse"), Class.forName("com.lark.oapi.card.CardActionHandler"));
      m.invoke(servletAdapter, request, response, CARD_ACTION_HANDLER);
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException("飞书SDK依赖的javax.servlet类缺失，handleCardAction不可用", e);
    } catch (Exception e) {
      throw new RuntimeException("飞书卡片回调处理失败", e);
    }
  }
}
