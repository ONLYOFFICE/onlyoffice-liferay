/**
 *
 * (c) Copyright Ascensio System SIA 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package com.onlyoffice.liferay.docs.controller;

import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.exception.SystemException;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.onlyoffice.liferay.docs.utils.FileEntryUtils;
import com.onlyoffice.manager.settings.SettingsManager;
import com.onlyoffice.model.documenteditor.Callback;
import com.onlyoffice.service.documenteditor.callback.CallbackService;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

@Component(service = CallbackController.class)
@Consumes("application/json")
@Produces("application/json")
@Path("/callback")
public class CallbackController {
    private static final Log log = LogFactoryUtil.getLog(CallbackController.class);

    @Reference
    private CallbackService callbackService;
    @Reference
    private SettingsManager settingsManager;
    @Reference
    private FileEntryUtils fileEntryUtils;

    @POST
    @Path("/{groupId}/{uuid}")
    public Response callback(
            final @Context HttpHeaders headers,
            final @PathParam("groupId") long groupId,
            final @PathParam("uuid") String uuid,
            final @QueryParam("userId") String userId,
            final Callback callback) {
        String authorizationHeader = headers.getHeaderString(settingsManager.getSecurityHeader());

        Callback verifiedCallback;
        try {
            verifiedCallback = callbackService.verifyCallback(callback, authorizationHeader);
        } catch (Exception e) {
            log.error(e, e);

            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        try {
            callbackService.processCallback(
                    verifiedCallback,
                    fileEntryUtils.formatFileId(groupId, uuid)
            );
        } catch (Exception e) {
            log.error(e, e);

            // Document Server retries the final save on a 5xx only. A refusal would fail the same way again, while a
            // failure of the server's own, such as a database transaction conflict, may pass on a retry
            if (isRefusal(e)) {
                return Response.status(Response.Status.BAD_REQUEST).build();
            }

            return Response.status(Response.Status.INTERNAL_SERVER_ERROR).build();
        }

        return Response.ok("{\"error\": 0}").build();
    }

    private static boolean isRefusal(final Throwable throwable) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            if (cause instanceof SystemException) {
                return false;
            }

            if (cause instanceof PortalException) {
                return true;
            }
        }

        return false;
    }
}
