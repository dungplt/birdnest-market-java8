-- The public search reads the business name of the newest approved request of each seller.
CREATE INDEX idx_seller_request_approved ON seller_request (user_id, id)
  WHERE status = 'APPROVED';
