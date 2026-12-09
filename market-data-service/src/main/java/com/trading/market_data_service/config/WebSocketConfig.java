package com.trading.market_data_service.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker

/**
 * 1. Client connects to /ws enspoint
 * 2. client subscribes to/topic/prices/{symbol}
 * 3. Server publishes price updates to that topic
 * 4. Client receives update in real time -no polling needed
 *
 * This is how exactly Zerodha/ Robinhood/ Groww stream real time prices
 */

public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry){
        //Topics prefixed with /topic -> broadcast to all subscribers
        registry.enableSimpleBroker("/topic");

        //Application destination prefix
        //Client message to /app/** are routed to @MessageMapping methods
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry){

        //WebSocket endpoint - clients connect here
        //SockJS fallback for browsers that don't support WebSocket

        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

}
