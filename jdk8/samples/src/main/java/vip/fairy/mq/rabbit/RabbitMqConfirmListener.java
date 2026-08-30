package vip.fairy.mq.rabbit;

import com.rabbitmq.client.ConfirmListener;

public class RabbitMqConfirmListener implements ConfirmListener {

  @Override
  public void handleAck(long deliveryTag, boolean multiple) {
    System.out.println("handleAck()    deliveryTag :" + deliveryTag + ",multiple :" + multiple);
  }

  @Override
  public void handleNack(long deliveryTag, boolean multiple) {
    System.out.println("handleNack()   deliveryTag :" + deliveryTag + ",multiple :" + multiple);

  }
}
