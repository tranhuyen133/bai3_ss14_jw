package re.bai3_ss14.service;

import jakarta.persistence.OptimisticLockException;
import org.hibernate.Session;
import org.hibernate.Transaction;
import re.bai1_ss14.config.HibernateUtils;
import re.bai1_ss14.model.Order;
import re.bai1_ss14.model.Product;

public class FlashSaleOptimisticService {

    public String buyNow(Long productId, Long customerId, int quantity) {
        Session session = HibernateUtils.getSessionFactory().openSession();
        Transaction transaction = null;

        try {
            transaction = session.beginTransaction();

            Product product = session.get(Product.class, productId);

            if (product == null) {
                throw new RuntimeException("Sản phẩm không tồn tại");
            }

            if (product.getStock() < quantity) {
                transaction.rollback();
                return "Hết hàng";
            }

            Order order = new Order();
            order.setCustomerId(customerId);
            order.setProductId(productId);
            order.setQuantity(quantity);
            order.setStatus("CONFIRMED");
            session.persist(order);

            product.setStock(product.getStock() - quantity);
            session.update(product);

            transaction.commit();
            return "Đặt hàng thành công";

        } catch (OptimisticLockException e) {
            if (transaction != null) {
                transaction.rollback();
            }
            return "Hệ thống đang bận, vui lòng thử lại sau";

        } catch (Exception e) {
            if (transaction != null) {
                transaction.rollback();
            }
            return "Hệ thống đang bận, vui lòng thử lại sau";

        } finally {
            session.close();
        }
    }
}