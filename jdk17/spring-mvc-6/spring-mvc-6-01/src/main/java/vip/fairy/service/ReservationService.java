package vip.fairy.service;

import vip.fairy.domain.Reservation;

import java.util.List;

public interface ReservationService {

  List<Reservation> query(String courtName);

}
