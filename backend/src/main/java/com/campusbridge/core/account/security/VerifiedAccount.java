package com.campusbridge.core.account.security;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.method.HandleAuthorizationDenied;
import org.springframework.security.authorization.method.MethodAuthorizationDeniedHandler;
import org.springframework.stereotype.Component;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("principal.verified")
@HandleAuthorizationDenied(handlerClass = VerifiedAccount.Denied.class)
public @interface VerifiedAccount {
    @Component
    class Denied implements MethodAuthorizationDeniedHandler {
        @Override
        public Object handleDeniedInvocation(MethodInvocation invocation, AuthorizationResult result) {
            throw new BusinessException(ErrorCode.VERIFICATION_REQUIRED);
        }
    }
}
