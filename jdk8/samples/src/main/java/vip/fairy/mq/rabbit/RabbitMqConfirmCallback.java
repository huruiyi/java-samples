package vip.fairy.mq.rabbit;

import com.rabbitmq.client.ConfirmCallback;

public class RabbitMqConfirmCallback implements ConfirmCallback {

  @Override
  public void handle(long deliveryTag, boolean multiple) {
    System.out.println("handle(long deliveryTag, boolean multiple) deliveryTag :" + deliveryTag + ",multiple :" + multiple);
  }

}
