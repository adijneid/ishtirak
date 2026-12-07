package org.example.ishtirak.server.security;

import io.grpc.ForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import org.example.ishtirak.server.auth.AuthService;
import org.example.ishtirak.server.exception.ApiException;
import org.example.ishtirak.server.exception.GrpcErrors;
import org.example.ishtirak.server.exception.UnauthorizedException;
import org.springframework.grpc.server.GlobalServerInterceptor;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Secures every gRPC call. The client sends the same JWT as for REST in the call metadata
 * ("authorization: Bearer token"); this server interceptor checks it before the service method runs
 * and puts the caller in the Spring Security context, exactly like JwtAuthenticationFilter does for
 * REST. That is why {@code @PreAuthorize} and CurrentUser work the same on both sides.
 * No or bad token -> UNAUTHENTICATED, disabled account -> PERMISSION_DENIED.
 */
@Component
@GlobalServerInterceptor
public class GrpcAuthInterceptor implements ServerInterceptor {
    private static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final String BEARER = "Bearer ";

    private final AuthService authService;

    /**
     * @param authService verifies the token and reads the account
     */
    public GrpcAuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    /**
     * @param call    the incoming call
     * @param headers its metadata, where the token is expected
     * @param next    the rest of the interceptor chain, ending in the service method
     * @param <ReqT>  request message type
     * @param <RespT> response message type
     * @return the listener of the call; an empty one if the call was closed with an error status
     */
    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call, Metadata headers,
                                                                 ServerCallHandler<ReqT, RespT> next) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        try {
            String header = headers.get(AUTHORIZATION);
            if (header == null || !header.startsWith(BEARER)) {
                throw new UnauthorizedException("UNAUTHORIZED", "Missing token, please log in");
            }
            context.setAuthentication(authService.authenticate(header.substring(BEARER.length()).trim()).toAuthentication());
        } catch (ApiException e) {
            call.close(GrpcErrors.status(e), GrpcErrors.trailers(e));
            return new ServerCall.Listener<>() { };
        }
        return new AuthenticatedListener<>(inContext(context, () -> next.startCall(call, headers)), context);
    }

    /**
     * Runs an action with the given security context bound to the current thread, then clears it.
     *
     * @param context the security context of the caller
     * @param action  the work to run as that caller
     * @param <T>     type of the result
     * @return what the action returned
     */
    private static <T> T inContext(SecurityContext context, java.util.function.Supplier<T> action) {
        SecurityContextHolder.setContext(context);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /**
     * gRPC runs the steps of a call (message received, half close, ...) as separate tasks on pool
     * threads, and the security context is bound to a thread. This listener sets the caller's context
     * around every step and clears it afterwards, so a pooled thread never keeps another user's identity.
     *
     * @param <ReqT> request message type
     */
    private static final class AuthenticatedListener<ReqT>
            extends ForwardingServerCallListener.SimpleForwardingServerCallListener<ReqT> {
        private final SecurityContext context;

        /**
         * @param delegate the listener of the real call, which receives every step
         * @param context  the security context of the authenticated caller
         */
        private AuthenticatedListener(ServerCall.Listener<ReqT> delegate, SecurityContext context) {
            super(delegate);
            this.context = context;
        }

        /**
         * Runs one step of the call with the caller's security context set on the current thread.
         *
         * @param step the listener callback to forward
         */
        private void run(Runnable step) {
            inContext(context, () -> {
                step.run();
                return null;
            });
        }

        /**
         * Forwards a received request message with the caller's security context set.
         *
         * @param message the request message
         */
        @Override
        public void onMessage(ReqT message) {
            run(() -> super.onMessage(message));
        }

        /** Forwards the end of the client's messages with the caller's security context set. */
        @Override
        public void onHalfClose() {
            // unary and server-streaming service methods are invoked here
            run(super::onHalfClose);
        }

        /** Forwards the cancellation of the call with the caller's security context set. */
        @Override
        public void onCancel() {
            run(super::onCancel);
        }

        /** Forwards the completion of the call with the caller's security context set. */
        @Override
        public void onComplete() {
            run(super::onComplete);
        }

        /** Forwards the ready signal of the call with the caller's security context set. */
        @Override
        public void onReady() {
            run(super::onReady);
        }
    }
}
