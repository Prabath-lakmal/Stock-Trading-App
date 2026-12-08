package com.trading.market_data_service.service;

import com.trading.market_data_service.dto.StockPrice;
import com.trading.market_data_service.entity.Stock;
import com.trading.market_data_service.repository.StockRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class MarketDataService {

    private final StockRepository stockRepository;
    private final Random random = new Random();
    private  final RedisTemplate<String, Object> redisTemplate;

    private static final String PRICE_KEY_PREFIX = "stock:price:";

//    ConcurrentHashMap for -thread
    private final Map<String, StockPrice> stockPrices = new ConcurrentHashMap<>();

//    Initialize Stock prices
//    @PostConstruct - runs when context is ready
    @PostConstruct
    public void initializePrices(){
        log.info("Loading stock data...");

        List<Stock> stocks = stockRepository.findByActiveTrue();

        if (stocks.isEmpty()){
            log.warn("No active stock found!");
            return;
        }
        stocks.forEach(stock -> {
            StockPrice stockPrice = new StockPrice();

            stockPrice.setSymbol(stock.getSymbol());
            stockPrice.setCompanyName(stock.getCompanyName());
            stockPrice.setPrice(stock.getInitialPrice());
            stockPrice.setOpen(stock.getInitialPrice());
            stockPrice.setHigh(stock.getInitialPrice());
            stockPrice.setLow(stock.getInitialPrice());
            stockPrice.setChange(BigDecimal.ZERO);
            stockPrice.setChangePercent(BigDecimal.ZERO);
            stockPrice.setVolume(0L);
            stockPrice.setTimestamp(LocalDateTime.now());

            stockPrices.put(stock.getSymbol(), stockPrice);

            log.info("Loaded: {} at {}",
                    stock.getSymbol(), stock.getInitialPrice());
        });

        log.info("Initialized {} stocks",
                stockPrices.size());
    }

//    Scheduling price update - every 2 second
    @Scheduled(fixedRateString = "{market.price-update-interval}")
    public void updatePrices(){

        if (stockPrices.isEmpty()){
            log.warn("No stock loaded");
            return;
        }

        stockPrices.forEach((symbol, currentPrice) -> {
            BigDecimal oldPrice = currentPrice.getPrice();

//            + - 0.5 price movement
            double priceMovement = (random.nextDouble() - 0.5) * 0.5;

            BigDecimal priceChange = oldPrice
                    .multiply(BigDecimal.valueOf(
                        priceMovement / 100))
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal newPrice = oldPrice
                    .add(priceChange)
                    .setScale(2, RoundingMode.HALF_UP);

            //Prevent negative price
            if (newPrice.compareTo(BigDecimal.valueOf(1)) < 0){
                newPrice = BigDecimal.valueOf(1);
            }

            BigDecimal changeAmount = oldPrice
                    .subtract(currentPrice.getOpen())
                    .setScale(1, RoundingMode.HALF_UP);


            BigDecimal changePercent = changeAmount
                    .divide(currentPrice.getOpen(),4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(2, RoundingMode.HALF_UP);

            //Update High and Low
            BigDecimal newHigh = newPrice
                    .compareTo(currentPrice.getHigh()) > 0 ? newPrice : currentPrice.getHigh();

            BigDecimal newLow = newPrice
                    .compareTo(currentPrice.getLow()) < 0 ? newPrice : currentPrice.getLow();

            currentPrice.setPrice(newPrice);
            currentPrice.setChange(changeAmount);
            currentPrice.setChangePercent(changePercent);
            currentPrice.setHigh(newHigh);
            currentPrice.setLow(newLow);
            currentPrice.setTimestamp(LocalDateTime.now());


            // 1. Redis
            redisTemplate.opsForValue().set(
                    PRICE_KEY_PREFIX + symbol, currentPrice);

            //2. Broadcast via WebSocket -> all clients
        });


    }

}
