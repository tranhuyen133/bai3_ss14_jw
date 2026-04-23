package re.bai3_ss14.service;

import org.hibernate.LockMode;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.exception.LockAcquisitionException;
import re.bai1_ss14.config.HibernateUtils;
import re.bai1_ss14.model.Order;
import re.bai1_ss14.model.Product;

public class FlashSaleService {

    public String buyNow(Long productId, Long customerId, int quantity) {
        Session session = HibernateUtils.getSessionFactory().openSession();
        // Mở Session để thao tác với database.
        // Nhưng nếu chỉ mở Session mà không kiểm soát Transaction + Locking phù hợp,
        // hệ thống vẫn có thể bị bán lố khi nhiều người cùng mua một lúc.

        try {
            Product product = session.get(Product.class, productId);
            // Đọc sản phẩm từ database theo productId.

            if (product == null) {
                return "Sản phẩm không tồn tại";
            }
            // Nếu sản phẩm không tồn tại thì dừng luôn.

            // Kiểm tra tồn kho
            if (product.getStock() < quantity) {
                return "Hết hàng";
            }
            // Nếu tồn kho không đủ thì báo hết hàng.

            // Vấn đề concurrency nằm ở đây:
            // Nếu 2 thread cùng chạy tới đoạn này gần như đồng thời,
            // cả 2 đều có thể cùng đọc thấy stock hiện tại vẫn còn đủ.
            //
            // Ví dụ:
            // - Kho chỉ còn 1 sản phẩm
            // - Thread A đọc stock = 1
            // - Thread B cũng đọc stock = 1
            // - Cả 2 đều vượt qua điều kiện kiểm tra stock
            //
            // Khi đó cả 2 luồng đều nghĩ rằng còn hàng và tiếp tục tạo đơn.

            // Tạo đơn hàng
            Order order = new Order();
            order.setCustomerId(customerId);
            order.setProductId(productId);
            order.setQuantity(quantity);
            order.setStatus("CONFIRMED");
            session.persist(order);
            // Đơn hàng được tạo thành công dựa trên dữ liệu stock vừa đọc.
            // Nhưng dữ liệu đó có thể đã cũ nếu có thread khác cũng đang xử lý cùng lúc.

            // Trừ kho
            product.setStock(product.getStock() - quantity);
            session.update(product);
            // Đây là bước cập nhật tồn kho.
            // Nếu không có Isolation Level phù hợp hoặc cơ chế Locking,
            // nhiều transaction có thể cùng sửa stock dựa trên cùng một giá trị ban đầu.
            //
            // Hậu quả:
            // - Kho thực tế chỉ có 5 máy
            // - Nhưng hệ thống có thể tạo thành công cho 10 đơn
            // => xảy ra hiện tượng over-selling (bán lố)

            // Thiệt hại:
            // - Xác nhận đơn vượt quá số lượng thật trong kho
            // - Khách đặt thành công nhưng không có hàng để giao
            // - Phát sinh khiếu nại, hoàn tiền, ảnh hưởng uy tín hệ thống

            return "Đặt hàng thành công";

        } catch (Exception e) {
            // Nếu không xử lý ngoại lệ tranh chấp đúng cách,
            // hệ thống có thể crash hoặc trả lỗi kỹ thuật khó hiểu cho người dùng.
            return "Hệ thống đang bận, vui lòng thử lại sau";
        } finally {
            session.close();
            // Đóng Session.
            // Nhưng chỉ đóng Session thì không đủ để chống bán lố.
            // Cần kết hợp Transaction với Isolation Level hoặc Locking
            // như Optimistic Lock (@Version) hoặc Pessimistic Write Lock.
        }
    }
}
