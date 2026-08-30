package vip.fairy.mq.rabbit;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.ReturnListener;

public class RabbitMqReturnListener implements ReturnListener {

  @Override
  public void handleReturn(int replyCode, String replyText, String exchange, String routingKey, AMQP.BasicProperties properties, byte[] body) {
    System.out.println("replyCode : " + replyCode + "  replyText ：" + replyText + "  exchange ：" + exchange + "  routingKey ：" + routingKey);
  }
}
