package com.easymusic.api;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.domain.AlipayTradePagePayModel;
import com.alipay.api.domain.AlipayTradeQueryModel;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.easymusic.entity.config.AppConfig;
import com.easymusic.entity.dto.PayOrderNotifyDTO;
import com.easymusic.entity.enums.PayOrderTypeEnum;
import com.easymusic.exception.BusinessException;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service("payChannel4Alipay")
@Slf4j
public class PayChannel4AlipayImpl implements PayChannelService {

    private static final String RETURN_CODE_SUCCESS = "TRADE_SUCCESS";
    private static final String RETURN_CODE_FINISHED = "TRADE_FINISHED";

    private static final String URL_NOTIFY = "/api/payNotify/payNotify4Alipay/%d";

    @Resource
    private AppConfig appConfig;

    private AlipayClient getAlipayClient() {
        return new DefaultAlipayClient(
                appConfig.getAlipayGateway(),
                appConfig.getAlipayAppId(),
                appConfig.getAlipayPrivateKey(),
                "json",
                "UTF-8",
                appConfig.getAlipayPublicKey(),
                "RSA2"
        );
    }

    @Override
    public String getPayUrl(String orderId, BigDecimal amount, String productName) {
        try {
            AlipayClient alipayClient = getAlipayClient();

            // 创建API对应的request
            AlipayTradePagePayRequest request = new AlipayTradePagePayRequest();
            // 设置异步通知地址
            request.setNotifyUrl(appConfig.getWebDomain() + String.format(URL_NOTIFY, PayOrderTypeEnum.PAY_ALIPAY.getType()));

            // 封装请求支付信息
            AlipayTradePagePayModel model = new AlipayTradePagePayModel();
            model.setOutTradeNo(orderId);
            model.setTotalAmount(amount.setScale(2, BigDecimal.ROUND_HALF_UP).toString());
            model.setSubject(productName);
            model.setProductCode("FAST_INSTANT_TRADE_PAY");
            model.setTimeoutExpress("10m");
            request.setBizModel(model);

            // 生成支付链接
            String payUrl = alipayClient.pageExecute(request, "GET").getBody();
            log.info("支付宝支付链接生成成功，订单号: {}", orderId);

            // 生成二维码图片的base64编码
            String qrCodeBase64 = generateQRCodeBase64(payUrl);
            return qrCodeBase64;

        } catch (AlipayApiException e) {
            log.error("支付宝支付失败", e);
            throw new BusinessException("支付宝支付失败: " + e.getErrMsg());
        }
    }

    /**
     * 生成二维码图片的Base64编码
     */
    private String generateQRCodeBase64(String content) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);

            QRCodeWriter qrCodeWriter = new QRCodeWriter();
            BitMatrix bitMatrix = qrCodeWriter.encode(content, BarcodeFormat.QR_CODE, 300, 300, hints);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", outputStream);
            byte[] qrCodeBytes = outputStream.toByteArray();

            return "data:image/png;base64," + Base64.getEncoder().encodeToString(qrCodeBytes);
        } catch (Exception e) {
            log.error("生成二维码失败", e);
            throw new BusinessException("生成二维码失败");
        }
    }

    @Override
    public PayOrderNotifyDTO queryOrder(String orderId) {
        try {
            AlipayClient alipayClient = getAlipayClient();
            AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();

            AlipayTradeQueryModel model = new AlipayTradeQueryModel();
            model.setOutTradeNo(orderId);
            request.setBizModel(model);

            AlipayTradeQueryResponse response = alipayClient.execute(request);
            if (!response.isSuccess()) {
                log.warn("支付宝查询订单失败: {}", response.getSubMsg());
                return null;
            }

            String tradeStatus = response.getTradeStatus();
            if (!RETURN_CODE_SUCCESS.equals(tradeStatus) && !RETURN_CODE_FINISHED.equals(tradeStatus)) {
                return null;
            }

            PayOrderNotifyDTO dto = new PayOrderNotifyDTO();
            dto.setOrderId(orderId);
            dto.setChannelOrderId(response.getTradeNo());
            return dto;

        } catch (AlipayApiException e) {
            log.error("支付宝查询订单失败", e);
            return null;
        }
    }

    @Override
    public PayOrderNotifyDTO checkPayNotify(Map<String, Object> params, String jsonBody) {
        try {
            // 将参数转换为Map<String, String>
            Map<String, String> paramsMap = new HashMap<>();
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                if (entry.getValue() != null) {
                    paramsMap.put(entry.getKey(), entry.getValue().toString());
                }
            }

            // 验证签名
            boolean signVerified = AlipaySignature.rsaCheckV1(
                    paramsMap,
                    appConfig.getAlipayPublicKey(),
                    "UTF-8",
                    "RSA2"
            );

            if (!signVerified) {
                log.error("支付宝回调签名验证失败");
                throw new BusinessException("支付宝回调签名验证失败");
            }

            // 验证交易状态
            String tradeStatus = paramsMap.get("trade_status");
            if (!RETURN_CODE_SUCCESS.equals(tradeStatus) && !RETURN_CODE_FINISHED.equals(tradeStatus)) {
                log.warn("支付宝交易状态不正确: {}", tradeStatus);
                throw new BusinessException("支付宝交易状态不正确");
            }

            // 返回订单信息
            PayOrderNotifyDTO dto = new PayOrderNotifyDTO();
            dto.setOrderId(paramsMap.get("out_trade_no"));
            dto.setChannelOrderId(paramsMap.get("trade_no"));
            return dto;

        } catch (AlipayApiException e) {
            log.error("支付宝回调处理失败", e);
            throw new BusinessException("支付宝回调处理失败");
        }
    }
}